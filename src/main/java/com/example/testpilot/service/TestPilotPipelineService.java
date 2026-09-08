package com.example.testpilot.service;

import com.example.testpilot.exception.TestPilotException;
import com.example.testpilot.model.AnalysisResult;
import com.example.testpilot.model.JavaFile;
import com.example.testpilot.model.PipelineStatus;
import com.example.testpilot.model.TestPlan;
import com.example.testpilot.model.TestResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;

/**
 * The orchestrator: runs the whole TestPilot pipeline, one phase after
 * another, exactly in the order described in the project brief:
 *
 *   clone -> analyze -> (for each class: plan -> generate -> run ->
 *   repair if needed) -> measure coverage -> branch -> commit -> push
 *   -> open a Pull Request
 *
 * This class does not contain any Git, Maven, or AI logic itself - it
 * only calls the other services in the right order and keeps track of
 * progress, so the REST controller has something simple to report to
 * the UI while a run is in progress.
 *
 * Every phase transition is also logged with SLF4J (Spring Boot's
 * built-in logging), so you can watch a run happen live in the
 * terminal running "mvn spring-boot:run" - not just through the UI.
 */
@Service
public class TestPilotPipelineService {

    private static final Logger log = LoggerFactory.getLogger(TestPilotPipelineService.class);

    private final RepositoryService repositoryService;
    private final CodeAnalyzerService codeAnalyzerService;
    private final ChunkingService chunkingService;
    private final TestPilotAgent testPilotAgent;
    private final TestGeneratorService testGeneratorService;
    private final TestRunnerService testRunnerService;
    private final CoverageService coverageService;
    private final GitService gitService;
    private final GitHubService gitHubService;

    private final String githubToken;
    private final String baseBranch;
    private final int maxRepairAttempts;

    // Simple in-memory state for the one run TestPilot supports at a
    // time. A real multi-user product would store this per-user in a
    // database; for this project, one run at a time is enough and
    // keeps things easy to follow.
    private volatile PipelineStatus status = PipelineStatus.IDLE;
    private volatile AnalysisResult result = new AnalysisResult();

    // Extra "what's happening right now" details the UI shows while a
    // run is in progress - which class TestPilot is currently working
    // on, and how far through the list it is.
    private volatile String currentClassName = "";
    private volatile int currentClassIndex = 0;
    private volatile int totalClassesToProcess = 0;

    public TestPilotPipelineService(RepositoryService repositoryService,
                                     CodeAnalyzerService codeAnalyzerService,
                                     ChunkingService chunkingService,
                                     TestPilotAgent testPilotAgent,
                                     TestGeneratorService testGeneratorService,
                                     TestRunnerService testRunnerService,
                                     CoverageService coverageService,
                                     GitService gitService,
                                     GitHubService gitHubService,
                                     @Value("${github.token:}") String githubToken,
                                     @Value("${testpilot.base-branch:main}") String baseBranch,
                                     @Value("${testpilot.max-repair-attempts:3}") int maxRepairAttempts) {
        this.repositoryService = repositoryService;
        this.codeAnalyzerService = codeAnalyzerService;
        this.chunkingService = chunkingService;
        this.testPilotAgent = testPilotAgent;
        this.testGeneratorService = testGeneratorService;
        this.testRunnerService = testRunnerService;
        this.coverageService = coverageService;
        this.gitService = gitService;
        this.gitHubService = gitHubService;
        this.githubToken = githubToken;
        this.baseBranch = baseBranch;
        this.maxRepairAttempts = maxRepairAttempts;
    }

    public synchronized void startPipeline(String repositoryUrl) {
        boolean alreadyRunning = status != PipelineStatus.IDLE
                && status != PipelineStatus.COMPLETED
                && status != PipelineStatus.FAILED;

        if (alreadyRunning) {
            throw new TestPilotException("A TestPilot run is already in progress");
        }

        status = PipelineStatus.CLONING;
        result = new AnalysisResult();
        currentClassName = "";
        currentClassIndex = 0;
        totalClassesToProcess = 0;

        log.info("=== Starting TestPilot run for {} ===", repositoryUrl);

        // Runs in the background so the "start" REST call can return
        // immediately, and the UI can poll /api/testpilot/status while
        // the whole pipeline (which can take several minutes) runs.
        Thread pipelineThread = new Thread(() -> runPipeline(repositoryUrl), "testpilot-pipeline");
        pipelineThread.setDaemon(true);
        pipelineThread.start();
    }

    public PipelineStatus getStatus() {
        return status;
    }

    public AnalysisResult getResult() {
        return result;
    }

    public String getCurrentClassName() {
        return currentClassName;
    }

    public int getCurrentClassIndex() {
        return currentClassIndex;
    }

    public int getTotalClassesToProcess() {
        return totalClassesToProcess;
    }

    private void runPipeline(String repositoryUrl) {
        try {
            status = PipelineStatus.CLONING;
            log.info("[1/8] Cloning {}", repositoryUrl);
            String clonedPath = repositoryService.cloneRepository(repositoryUrl);

            // Not every repository has its pom.xml at the very top level -
            // find the real Maven project root before running any mvn or
            // git commands, so we never operate from the wrong folder.
            String repositoryPath = repositoryService.findMavenProjectRoot(clonedPath);
            log.info("Using Maven project root: {}", repositoryPath);

            status = PipelineStatus.ANALYZING;
            log.info("[2/8] Analyzing Java files under {}", repositoryPath);
            List<JavaFile> javaFiles = codeAnalyzerService.analyzeRepository(repositoryPath);
            result.setClassesFound(javaFiles.size());
            totalClassesToProcess = javaFiles.size();
            log.info("Found {} production class(es): {}", javaFiles.size(),
                    javaFiles.stream().map(JavaFile::getClassName).toList());

            status = PipelineStatus.MEASURING_COVERAGE;
            log.info("[3/8] Measuring coverage before any generated tests are added");
            result.setCoverageBeforePercent(coverageService.measureLineCoveragePercent(repositoryPath));
            log.info("Coverage before: {}%", result.getCoverageBeforePercent());

            List<String> classesTested = new ArrayList<>();

            log.info("[4/8] Planning, generating, running and (if needed) repairing tests, class by class");
            int index = 0;
            for (JavaFile javaFile : javaFiles) {
                index++;
                currentClassIndex = index;
                currentClassName = javaFile.getClassName();
                log.info("--- Class {}/{}: {} ---", index, javaFiles.size(), javaFile.getClassName());
                processOneClass(repositoryPath, javaFile, classesTested);
            }

            result.setClassesSelectedForTesting(classesTested.size());
            currentClassName = "";

            status = PipelineStatus.MEASURING_COVERAGE;
            log.info("[5/8] Measuring coverage after the generated tests");
            result.setCoverageAfterPercent(coverageService.measureLineCoveragePercent(repositoryPath));
            log.info("Coverage after: {}%", result.getCoverageAfterPercent());

            if (classesTested.isEmpty()) {
                log.info("[6-8/8] No class needed tests, or none were generated - nothing to push");
            } else if (githubToken.isBlank()) {
                // No GITHUB_TOKEN configured. Pushing a branch and opening a
                // Pull Request both require write access to GitHub, which
                // (unlike cloning) can never be done anonymously - so instead
                // of failing the whole run, we simply skip this last step.
                // Everything else (tests generated, passed, coverage) is
                // still recorded in the result; pullRequestUrl just stays
                // empty, and the UI already handles that case.
                log.info("[6-8/8] Skipping branch/push/PR - no GITHUB_TOKEN is configured");
                result.setErrorMessage("Tests were generated and run, but no GITHUB_TOKEN was "
                        + "configured, so the branch was not pushed and no Pull Request was opened.");
            } else {
                log.info("[6/8] Creating branch, committing and pushing generated tests");
                pushChangesAndOpenPullRequest(repositoryPath, repositoryUrl, classesTested);
                log.info("Pull Request opened: {}", result.getPullRequestUrl());
            }

            status = PipelineStatus.COMPLETED;
            log.info("=== TestPilot run COMPLETED: {} generated, {} passed, {} repaired, {} need manual review ===",
                    result.getTestsGenerated(), result.getTestsPassed(),
                    result.getTestsRepaired(), result.getManualReviewCount());

        } catch (Exception e) {
            log.error("=== TestPilot run FAILED: {} ===", e.getMessage(), e);
            result.setErrorMessage(e.getMessage());
            status = PipelineStatus.FAILED;
        }
    }

    /**
     * Runs the plan -> generate -> run -> repair loop for one class.
     * If the class ends up with a passing test, its name is added to
     * classesTested so it gets included in the branch, commit and PR.
     */
    private void processOneClass(String repositoryPath, JavaFile javaFile, List<String> classesTested) {
        status = PipelineStatus.PLANNING_TESTS;
        String codeForAi = chunkingService.getContentForAi(javaFile.getSourceCode());
        TestPlan testPlan = testPilotAgent.planTests(javaFile.getClassName(), codeForAi, null);
        log.info("AI plan for {}: shouldTest={}, numberOfTests={}, reason=\"{}\"",
                javaFile.getClassName(), testPlan.isShouldTest(), testPlan.getNumberOfTests(), testPlan.getReason());

        if (!testPlan.isShouldTest()) {
            return;
        }

        String packageName = testGeneratorService.extractPackageName(javaFile.getSourceCode());

        status = PipelineStatus.GENERATING_TESTS;
        String testSource = testPilotAgent.generateTests(
                javaFile.getClassName(), packageName, codeForAi, testPlan);
        testGeneratorService.writeTestFile(repositoryPath, packageName, javaFile.getClassName(), testSource);
        result.setTestsGenerated(result.getTestsGenerated() + 1);
        log.info("Generated {}Test ({} scenarios)", javaFile.getClassName(), testPlan.getScenarios().size());

        String testClassName = javaFile.getClassName() + "Test";

        status = PipelineStatus.RUNNING_TESTS;
        TestResult testResult = testRunnerService.runSingleTestClass(repositoryPath, testClassName);
        log.info("Ran {}: passed={}, totalTests={}, failedTests={}",
                testClassName, testResult.isPassed(), testResult.getTotalTests(), testResult.getFailedTests());

        int repairAttempts = 0;
        while (!testResult.isPassed() && repairAttempts < maxRepairAttempts) {
            status = PipelineStatus.REPAIRING_TESTS;
            repairAttempts++;
            log.info("Repair attempt {}/{} for {}", repairAttempts, maxRepairAttempts, testClassName);
            testSource = testPilotAgent.repairTests(
                    javaFile.getSourceCode(), testSource, testResult.getOutput());
            testGeneratorService.writeTestFile(repositoryPath, packageName, javaFile.getClassName(), testSource);
            result.setTestsRepaired(result.getTestsRepaired() + 1);

            status = PipelineStatus.RUNNING_TESTS;
            testResult = testRunnerService.runSingleTestClass(repositoryPath, testClassName);
            log.info("Ran {} again after repair {}: passed={}, totalTests={}, failedTests={}",
                    testClassName, repairAttempts, testResult.isPassed(),
                    testResult.getTotalTests(), testResult.getFailedTests());
        }

        if (testResult.isPassed()) {
            result.setTestsPassed(result.getTestsPassed() + testResult.getTotalTests());
        } else {
            // Repaired the maximum number of times and it still fails -
            // per the project brief, we keep the generated test (a
            // human can fix it) but flag it instead of pretending it
            // passed.
            log.warn("Giving up on {} after {} repair attempt(s) - flagging for manual review. "
                    + "Last output:\n{}", testClassName, repairAttempts, testResult.getOutput());
            result.setManualReviewCount(result.getManualReviewCount() + 1);
            result.setTestsFailed(result.getTestsFailed() + testResult.getFailedTests());
        }

        classesTested.add(javaFile.getClassName());
    }

    private void pushChangesAndOpenPullRequest(String repositoryPath, String repositoryUrl,
                                                List<String> classesTested) {
        String branchName = "testpilot/generated-tests-" + System.currentTimeMillis();

        status = PipelineStatus.CREATING_BRANCH;
        gitService.createBranch(repositoryPath, branchName);
        gitService.commitGeneratedTests(repositoryPath, "test: add AI-generated tests");

        status = PipelineStatus.PUSHING;
        gitService.pushBranch(repositoryPath, branchName, repositoryUrl, githubToken);

        status = PipelineStatus.CREATING_PULL_REQUEST;
        String description = GitHubService.buildPullRequestDescription(classesTested, result);
        String pullRequestUrl = gitHubService.createPullRequest(
                repositoryUrl, githubToken, branchName, baseBranch,
                "TestPilot: Add automated tests", description);

        result.setPullRequestUrl(pullRequestUrl);
    }
}
