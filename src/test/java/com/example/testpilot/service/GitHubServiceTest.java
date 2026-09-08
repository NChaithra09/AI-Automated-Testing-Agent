package com.example.testpilot.service;

import com.example.testpilot.model.AnalysisResult;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GitHubServiceTest {

    @Test
    void parsesOwnerAndRepoFromAPlainUrl() {
        String[] ownerAndRepo = GitHubService.parseOwnerAndRepo("https://github.com/octocat/Hello-World");
        assertArrayEquals(new String[]{"octocat", "Hello-World"}, ownerAndRepo);
    }

    @Test
    void parsesOwnerAndRepoWhenUrlEndsInDotGit() {
        String[] ownerAndRepo = GitHubService.parseOwnerAndRepo("https://github.com/octocat/Hello-World.git");
        assertArrayEquals(new String[]{"octocat", "Hello-World"}, ownerAndRepo);
    }

    @Test
    void buildsAReadablePullRequestDescription() {
        AnalysisResult result = new AnalysisResult();
        result.setTestsGenerated(5);
        result.setTestsPassed(5);
        result.setTestsRepaired(1);
        result.setCoverageBeforePercent(45.0);
        result.setCoverageAfterPercent(78.0);

        String description = GitHubService.buildPullRequestDescription(
                List.of("UserService", "OrderService"), result);

        assertTrue(description.contains("UserService"));
        assertTrue(description.contains("OrderService"));
        assertTrue(description.contains("Tests generated: 5"));
        assertTrue(description.contains("Before: 45.0%"));
        assertTrue(description.contains("After: 78.0%"));
    }
}
