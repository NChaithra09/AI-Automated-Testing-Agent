package com.example.testpilot.service;

import com.example.testpilot.exception.TestPilotException;
import com.example.testpilot.model.TestResult;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Runs "mvn test" against the cloned repository, the same way a
 * developer would from the command line, and turns Maven's console
 * output into a simple TestResult.
 */
@Service
public class TestRunnerService {

    private static final Logger log = LoggerFactory.getLogger(TestRunnerService.class);

    // Matches lines Maven Surefire prints such as:
    // "Tests run: 6, Failures: 1, Errors: 0, Skipped: 0"
    private static final Pattern SUREFIRE_SUMMARY_PATTERN = Pattern.compile(
            "Tests run:\\s*(\\d+),\\s*Failures:\\s*(\\d+),\\s*Errors:\\s*(\\d+),\\s*Skipped:\\s*(\\d+)");

    private final int testTimeoutSeconds;

    public TestRunnerService(@Value("${test.timeout.seconds:600}") int testTimeoutSeconds) {
        this.testTimeoutSeconds = testTimeoutSeconds;
    }

    /**
     * Runs the whole project's test suite.
     */
    public TestResult runTests(String repositoryPath) {
        return runMaven(repositoryPath, "test", "-B");
    }

    /**
     * Runs just one test class, using Maven Surefire's "-Dtest" filter.
     * TestPilot uses this after generating (or repairing) a test, so
     * we only re-run the one class we just changed instead of the
     * whole suite every time - much faster, and the output is easier
     * for the AI (and a human) to read when repairing a failure.
     */
    public TestResult runSingleTestClass(String repositoryPath, String testClassSimpleName) {
        return runMaven(repositoryPath, "test", "-B", "-Dtest=" + testClassSimpleName);
    }

    private TestResult runMaven(String repositoryPath, String... mavenArguments) {
        String mavenCommand = usesMavenWrapper(repositoryPath) ? "./mvnw" : "mvn";

        String[] fullCommand = new String[mavenArguments.length + 1];
        fullCommand[0] = mavenCommand;
        System.arraycopy(mavenArguments, 0, fullCommand, 1, mavenArguments.length);

        log.info("Running: {} (in {})", String.join(" ", fullCommand), repositoryPath);

        ProcessBuilder processBuilder = new ProcessBuilder(fullCommand);
        processBuilder.directory(new File(repositoryPath));
        processBuilder.redirectErrorStream(true);

        try {
            Process process = processBuilder.start();
            String output = new String(process.getInputStream().readAllBytes());

            boolean finishedInTime = process.waitFor(testTimeoutSeconds, TimeUnit.SECONDS);
            if (!finishedInTime) {
                process.destroyForcibly();
                throw new TestPilotException(
                        "mvn test did not finish within " + testTimeoutSeconds + " seconds");
            }

            TestResult result = parseSurefireOutput(output);
            if (!result.isPassed()) {
                // Print the tail of Maven's output so the real reason for a
                // failure (a compile error, a missing POM, an assertion
                // failure, ...) is visible in the terminal immediately,
                // instead of only being sent to the AI for repair.
                String tail = output.length() > 1500 ? output.substring(output.length() - 1500) : output;
                log.warn("mvn command did not pass. Last part of the output:\n{}", tail);
            }
            return result;

        } catch (IOException e) {
            throw new TestPilotException("Could not run mvn test. Is Maven installed?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TestPilotException("mvn test was interrupted", e);
        }
    }

    private boolean usesMavenWrapper(String repositoryPath) {
        return Files.exists(new File(repositoryPath, "mvnw").toPath());
    }

    /**
     * Reads Maven's own summary line(s) out of the console output.
     * When there are multiple modules/test classes, Maven prints one
     * line per class and then a final totals line under "Results :" -
     * that final line is always the last match, so we use it.
     *
     * Separated from runMaven() so this parsing logic can be unit
     * tested with a hardcoded sample of real "mvn test" output, with
     * no need to actually run Maven.
     */
    static TestResult parseSurefireOutput(String output) {
        Matcher matcher = SUREFIRE_SUMMARY_PATTERN.matcher(output);

        int totalTests = 0;
        int failedTests = 0;
        boolean foundAnySummaryLine = false;

        while (matcher.find()) {
            foundAnySummaryLine = true;
            totalTests = Integer.parseInt(matcher.group(1));
            int failures = Integer.parseInt(matcher.group(2));
            int errors = Integer.parseInt(matcher.group(3));
            failedTests = failures + errors;
        }

        if (!foundAnySummaryLine) {
            // Most likely a compilation error before any test could run.
            return new TestResult(false, 0, 0, output);
        }

        boolean passed = failedTests == 0;
        return new TestResult(passed, totalTests, failedTests, output);
    }
}
