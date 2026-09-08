package com.example.testpilot.service;

import com.example.testpilot.exception.TestPilotException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.util.concurrent.TimeUnit;

/**
 * Runs the handful of Git commands TestPilot needs, the same way a
 * developer would type them in a terminal: create a branch, commit
 * the generated tests, and push the branch.
 *
 * TestPilot never commits directly to main/master - every run works
 * on its own new branch, so a human always reviews the change (as a
 * Pull Request, see GitHubService) before it can reach main.
 */
@Service
public class GitService {

    private static final Logger log = LoggerFactory.getLogger(GitService.class);
    private static final int GIT_COMMAND_TIMEOUT_SECONDS = 60;

    public void createBranch(String repositoryPath, String branchName) {
        runGitCommand(repositoryPath, "checkout", "-b", branchName);
    }

    /**
     * Stages and commits only the src/test folder - TestPilot never
     * writes anywhere else, so this is a simple, safe way to guarantee
     * we only ever commit generated tests, never production code.
     */
    public void commitGeneratedTests(String repositoryPath, String commitMessage) {
        runGitCommand(repositoryPath, "add", "src/test");
        runGitCommand(repositoryPath, "commit", "-m", commitMessage);
    }

    /**
     * Pushes branchName to the "origin" remote, using a GitHub token
     * for authentication instead of whatever credentials (if any) are
     * already configured on this machine - this keeps TestPilot
     * self-contained and working the same way in any environment.
     */
    public void pushBranch(String repositoryPath, String branchName,
                            String repositoryUrl, String githubToken) {
        String authenticatedUrl = buildAuthenticatedPushUrl(repositoryUrl, githubToken);
        runGitCommand(repositoryPath, "push", authenticatedUrl, branchName);
    }

    /**
     * Turns "https://github.com/owner/repo" plus a token into
     * "https://<token>@github.com/owner/repo.git" - the standard way
     * to authenticate a Git push over HTTPS without touching the
     * repository's saved remote configuration.
     *
     * Pure function, so it is unit tested directly with no Git
     * process involved.
     */
    static String buildAuthenticatedPushUrl(String repositoryUrl, String githubToken) {
        String withoutProtocol = repositoryUrl.replace("https://", "");
        String withoutTrailingGit = withoutProtocol.endsWith(".git")
                ? withoutProtocol.substring(0, withoutProtocol.length() - 4)
                : withoutProtocol;
        return "https://" + githubToken + "@" + withoutTrailingGit + ".git";
    }

    private void runGitCommand(String repositoryPath, String... arguments) {
        String[] fullCommand = new String[arguments.length + 1];
        fullCommand[0] = "git";
        System.arraycopy(arguments, 0, fullCommand, 1, arguments.length);

        log.info("Running: git {} (in {})", String.join(" ", arguments), repositoryPath);

        ProcessBuilder processBuilder = new ProcessBuilder(fullCommand);
        processBuilder.directory(new File(repositoryPath));
        processBuilder.redirectErrorStream(true);

        try {
            Process process = processBuilder.start();
            String output = new String(process.getInputStream().readAllBytes());

            boolean finishedInTime = process.waitFor(GIT_COMMAND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
            if (!finishedInTime) {
                process.destroyForcibly();
                throw new TestPilotException("git " + arguments[0] + " timed out");
            }

            if (process.exitValue() != 0) {
                throw new TestPilotException(
                        "git " + String.join(" ", arguments) + " failed:\n" + output);
            }

        } catch (IOException e) {
            throw new TestPilotException("Could not run git " + arguments[0] + ". Is git installed?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TestPilotException("git " + arguments[0] + " was interrupted", e);
        }
    }
}
