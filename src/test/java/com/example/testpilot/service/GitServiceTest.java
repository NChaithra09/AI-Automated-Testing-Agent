package com.example.testpilot.service;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GitServiceTest {

    @Test
    void buildsAnAuthenticatedPushUrlFromAPlainGitHubUrl() {
        String url = GitService.buildAuthenticatedPushUrl(
                "https://github.com/octocat/Hello-World", "ghp_abc123");

        assertEquals("https://ghp_abc123@github.com/octocat/Hello-World.git", url);
    }

    @Test
    void handlesAUrlThatAlreadyEndsInDotGit() {
        String url = GitService.buildAuthenticatedPushUrl(
                "https://github.com/octocat/Hello-World.git", "ghp_abc123");

        assertEquals("https://ghp_abc123@github.com/octocat/Hello-World.git", url);
    }
}
