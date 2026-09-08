package com.example.testpilot.service;

import com.example.testpilot.exception.TestPilotException;
import com.example.testpilot.model.AnalysisResult;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.List;
import java.util.Map;

/**
 * Talks to the GitHub REST API to open a Pull Request for the branch
 * GitService just pushed. This is the last step of the pipeline - a
 * human still has to review and merge the PR, TestPilot never merges
 * anything itself.
 */
@Service
public class GitHubService {

    private static final Logger log = LoggerFactory.getLogger(GitHubService.class);

    private final RestClient gitHubRestClient;

    public GitHubService() {
        this.gitHubRestClient = RestClient.builder()
                .baseUrl("https://api.github.com")
                .defaultHeader("Accept", "application/vnd.github+json")
                .build();
    }

    /**
     * Opens a Pull Request from branchName into baseBranch on the
     * given repository, and returns the URL of the created PR.
     */
    public String createPullRequest(String repositoryUrl, String githubToken, String branchName,
                                     String baseBranch, String title, String description) {
        String[] ownerAndRepo = parseOwnerAndRepo(repositoryUrl);
        String owner = ownerAndRepo[0];
        String repo = ownerAndRepo[1];

        Map<String, Object> requestBody = Map.of(
                "title", title,
                "head", branchName,
                "base", baseBranch,
                "body", description
        );

        log.info("Opening PR on {}/{}: {} -> {}", owner, repo, branchName, baseBranch);

        try {
            JsonNode response = gitHubRestClient.post()
                    .uri("/repos/{owner}/{repo}/pulls", owner, repo)
                    .header("Authorization", "Bearer " + githubToken)
                    .body(requestBody)
                    .retrieve()
                    .body(JsonNode.class);

            return response.path("html_url").asText();

        } catch (Exception e) {
            throw new TestPilotException("Could not create the Pull Request on GitHub: "
                    + e.getMessage(), e);
        }
    }

    /**
     * Pulls "owner" and "repo" out of a GitHub URL such as
     * "https://github.com/octocat/Hello-World" (with or without a
     * trailing ".git"). Pure function, unit tested with no network call.
     */
    static String[] parseOwnerAndRepo(String repositoryUrl) {
        String path = repositoryUrl
                .replace("https://github.com/", "")
                .replace("http://github.com/", "");

        if (path.endsWith(".git")) {
            path = path.substring(0, path.length() - 4);
        }
        if (path.endsWith("/")) {
            path = path.substring(0, path.length() - 1);
        }

        String[] parts = path.split("/");
        if (parts.length != 2) {
            throw new IllegalArgumentException("Could not parse owner/repo from " + repositoryUrl);
        }
        return parts;
    }

    /**
     * Builds the PR description body summarizing what TestPilot did,
     * in the format the project brief asked for. Pure function, so it
     * is easy to unit test and easy to tweak the wording independently
     * of the actual GitHub API call.
     */
    static String buildPullRequestDescription(List<String> classesTested, AnalysisResult result) {
        StringBuilder body = new StringBuilder();
        body.append("TestPilot generated automated tests for:\n");
        for (String className : classesTested) {
            body.append("- ").append(className).append("\n");
        }
        body.append("\n");
        body.append("Tests generated: ").append(result.getTestsGenerated()).append("\n");
        body.append("Tests passed: ").append(result.getTestsPassed()).append("\n");
        body.append("Tests repaired: ").append(result.getTestsRepaired()).append("\n\n");
        body.append("Coverage:\n");
        body.append(String.format("Before: %.1f%%%n", result.getCoverageBeforePercent()));
        body.append(String.format("After: %.1f%%%n", result.getCoverageAfterPercent()));
        body.append("\nPlease review these AI-generated tests before merging.\n");
        return body.toString();
    }
}
