package com.example.testpilot.service;

import com.example.testpilot.exception.RepositoryCloneException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.Optional;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;

/**
 * Downloads a copy of a GitHub repository onto local disk so the rest
 * of TestPilot can read and analyze its Java source files.
 *
 * Why we clone instead of reading the repository over the network:
 * once the code is on disk, every later step (finding .java files,
 * running "mvn test", running Git commands) is just working with a
 * normal local folder - the same way a developer would after running
 * "git clone" themselves.
 *
 * Why we clone into a temporary directory instead of, say, the
 * current folder: we never want to touch the developer's own working
 * copy of a project. Cloning into a fresh temp directory guarantees
 * TestPilot always starts from a clean, disposable copy of the code.
 */
@Service
public class RepositoryService {

    private static final Logger log = LoggerFactory.getLogger(RepositoryService.class);

    /**
     * How long we allow "git clone" to run before giving up, in seconds.
     * Read from application.properties (clone.timeout.seconds); defaults
     * to 120 seconds if that property is not set.
     *
     * This is injected through the constructor below - Spring creates
     * one RepositoryService and passes this value in when the
     * application starts. This is "constructor dependency injection":
     * the class declares what it needs, and Spring supplies it.
     */
    private final int cloneTimeoutSeconds;

    public RepositoryService(@Value("${clone.timeout.seconds:120}") int cloneTimeoutSeconds) {
        this.cloneTimeoutSeconds = cloneTimeoutSeconds;
    }

    /**
     * Clones the given GitHub repository into a new temporary directory
     * and returns the local path to that directory.
     *
     * @param repositoryUrl an HTTPS GitHub URL, e.g.
     *                       "https://github.com/octocat/Hello-World"
     * @return the absolute local path where the repository was cloned
     */
    public String cloneRepository(String repositoryUrl) {
        validateGitHubUrl(repositoryUrl);

        Path targetDirectory = createTemporaryDirectory();

        log.info("Cloning {} into {}", repositoryUrl, targetDirectory);
        runGitClone(repositoryUrl, targetDirectory);
        log.info("Clone finished: {}", targetDirectory);

        return targetDirectory.toAbsolutePath().toString();
    }

    /**
     * Not every repository has its pom.xml sitting at the very top
     * level - some (very commonly, when a project was created inside
     * an IDE and then pushed as-is) have it one or more folders down,
     * e.g. "my-repo/my-project/pom.xml" instead of "my-repo/pom.xml".
     *
     * Running "mvn test" from the wrong folder fails immediately with
     * a "no POM in this directory" error, and every step after that -
     * running tests, measuring coverage - fails the same way every
     * time, which looks confusing (lots of "failed" results) if you
     * don't know the real cause is just the wrong starting folder.
     *
     * This searches the cloned repository for the first pom.xml it can
     * find (checking the top level first, then going one folder
     * deeper at a time) and returns the folder that contains it - the
     * real Maven project root that every later step should use.
     */
    public String findMavenProjectRoot(String clonedRepositoryPath) {
        Path root = Path.of(clonedRepositoryPath);

        try (Stream<Path> allPomFiles = Files.walk(root)) {
            Optional<Path> nearestPomFile = allPomFiles
                    .filter(path -> path.getFileName().toString().equals("pom.xml"))
                    .filter(path -> !path.toString().contains("/target/"))
                    // Prefer the pom.xml closest to the top of the repository,
                    // in case a repo happens to contain more than one.
                    .min(Comparator.comparingInt(Path::getNameCount));

            if (nearestPomFile.isPresent()) {
                Path projectRoot = nearestPomFile.get().getParent();
                if (!projectRoot.equals(root)) {
                    log.info("pom.xml was not at the repository root - using {} as the Maven "
                            + "project root instead", projectRoot);
                }
                return projectRoot.toAbsolutePath().toString();
            }

        } catch (IOException e) {
            throw new RepositoryCloneException("Could not search for a pom.xml under " + clonedRepositoryPath, e);
        }

        log.warn("No pom.xml found anywhere under {} - mvn commands will likely fail", clonedRepositoryPath);
        return clonedRepositoryPath;
    }

    /**
     * A very small sanity check on the URL. We are not trying to cover
     * every possible valid Git URL format here - just making sure the
     * user gave us something that looks like a GitHub HTTPS URL before
     * we hand it to the "git" command.
     */
    private void validateGitHubUrl(String repositoryUrl) {
        if (repositoryUrl == null || repositoryUrl.isBlank()) {
            throw new IllegalArgumentException("Repository URL must not be empty");
        }

        boolean looksLikeGitHubUrl = repositoryUrl.startsWith("https://github.com/")
                || repositoryUrl.startsWith("http://github.com/");

        if (!looksLikeGitHubUrl) {
            throw new IllegalArgumentException(
                    "Only GitHub HTTPS URLs are supported, e.g. https://github.com/user/repo");
        }
    }

    /**
     * Creates a fresh, empty directory under the system's temp folder
     * (e.g. /tmp/testpilot-XXXXXXXX on Linux/macOS) to clone into.
     */
    private Path createTemporaryDirectory() {
        try {
            return Files.createTempDirectory("testpilot-");
        } catch (IOException e) {
            throw new RepositoryCloneException("Could not create a temporary directory for cloning", e);
        }
    }

    /**
     * Runs the same "git clone" command a developer would type in a
     * terminal, using ProcessBuilder to launch it as a child process.
     *
     * We use "--depth 1" (a shallow clone) because TestPilot only needs
     * the current state of the code, not the full commit history - this
     * makes cloning noticeably faster for large repositories.
     */
    private void runGitClone(String repositoryUrl, Path targetDirectory) {
        ProcessBuilder processBuilder = new ProcessBuilder(
                "git", "clone", "--depth", "1", repositoryUrl, targetDirectory.toString());

        // Merge the process's error output into its normal output, so we
        // can capture everything with a single stream below.
        processBuilder.redirectErrorStream(true);

        try {
            Process process = processBuilder.start();

            String processOutput = new String(process.getInputStream().readAllBytes());

            boolean finishedInTime = process.waitFor(cloneTimeoutSeconds, TimeUnit.SECONDS);
            if (!finishedInTime) {
                process.destroyForcibly();
                throw new RepositoryCloneException(
                        "git clone did not finish within " + cloneTimeoutSeconds + " seconds");
            }

            int exitCode = process.exitValue();
            if (exitCode != 0) {
                throw new RepositoryCloneException(
                        "git clone failed (exit code " + exitCode + "):\n" + processOutput);
            }

        } catch (IOException e) {
            throw new RepositoryCloneException("Could not run git clone. Is git installed?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new RepositoryCloneException("git clone was interrupted", e);
        }
    }
}
