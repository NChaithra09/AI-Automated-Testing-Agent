package com.example.testpilot.service;

import com.example.testpilot.exception.RepositoryCloneException;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * A small, real (not mocked) test for RepositoryService.
 *
 * This actually runs "git clone" against a tiny public GitHub
 * repository, so it needs network access. It exists to prove, in the
 * simplest way possible, that cloneRepository() really works - which
 * is exactly what we want to demo during Phase 1.
 */
class RepositoryServiceTest {

    // GitHub's own well-known tiny demo repository - a safe, stable
    // choice for a test like this because it is small and unlikely to
    // ever be deleted.
    private static final String SAMPLE_REPOSITORY_URL = "https://github.com/octocat/Hello-World";

    private final RepositoryService repositoryService = new RepositoryService(120);

    @Test
    void clonesARealRepositoryOntoLocalDisk() {
        String localPath = repositoryService.cloneRepository(SAMPLE_REPOSITORY_URL);

        File clonedFolder = new File(localPath);

        assertTrue(clonedFolder.exists(), "Cloned folder should exist on disk");
        assertTrue(clonedFolder.isDirectory(), "Cloned path should be a directory");

        File gitMetadataFolder = new File(clonedFolder, ".git");
        assertTrue(gitMetadataFolder.exists(), "A real git clone creates a .git folder");
    }

    @Test
    void rejectsUrlsThatDoNotLookLikeGitHubUrls() {
        assertThrows(IllegalArgumentException.class,
                () -> repositoryService.cloneRepository("not-a-url"));
    }

    @Test
    void rejectsBlankUrls() {
        assertThrows(IllegalArgumentException.class,
                () -> repositoryService.cloneRepository("   "));
    }

    @Test
    void wrapsGitFailuresInRepositoryCloneException() {
        // A GitHub URL that is well-formed but points to a repository
        // that does not exist - "git clone" itself will fail.
        assertThrows(RepositoryCloneException.class,
                () -> repositoryService.cloneRepository(
                        "https://github.com/this-user-does-not-exist-testpilot/nope"));
    }

    // --- findMavenProjectRoot: no network needed, just real temp folders ---

    @Test
    void returnsTheSameFolderWhenPomXmlIsAtTheTopLevel() throws IOException {
        Path repoRoot = Files.createTempDirectory("testpilot-repo-root-");
        Files.createFile(repoRoot.resolve("pom.xml"));

        String projectRoot = repositoryService.findMavenProjectRoot(repoRoot.toString());

        assertEquals(repoRoot.toString(), projectRoot);
    }

    @Test
    void findsPomXmlNestedOneFolderDown() throws IOException {
        // Mirrors a very common real-world layout: a repository whose
        // actual Maven project lives inside a subfolder, e.g.
        // "my-repo/my-project/pom.xml" instead of "my-repo/pom.xml".
        Path repoRoot = Files.createTempDirectory("testpilot-repo-root-");
        Path projectFolder = repoRoot.resolve("my-project");
        Files.createDirectories(projectFolder);
        Files.createFile(projectFolder.resolve("pom.xml"));

        String projectRoot = repositoryService.findMavenProjectRoot(repoRoot.toString());

        assertEquals(projectFolder.toString(), projectRoot);
    }

    @Test
    void fallsBackToTheOriginalFolderWhenNoPomXmlExistsAnywhere() throws IOException {
        Path repoRoot = Files.createTempDirectory("testpilot-repo-root-");

        String projectRoot = repositoryService.findMavenProjectRoot(repoRoot.toString());

        assertEquals(repoRoot.toString(), projectRoot);
    }
}
