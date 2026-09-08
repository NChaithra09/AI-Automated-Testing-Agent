package com.example.testpilot.service;

import com.example.testpilot.exception.TestPilotException;
import com.example.testpilot.model.TestPlan;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * The single AI component of TestPilot. Per the project's design, we
 * do not create a separate "agent" class for every little AI task -
 * one class with three clear responsibilities is easier to explain
 * and debug than ten small ones:
 *
 *   1. planTests()   - should this class be tested, and how?
 *   2. generateTests() - write the actual JUnit 5 test class
 *   3. repairTests()  - fix a generated test that failed
 *
 * All three responsibilities share one private helper, callChatCompletion,
 * which is the only method that actually talks to the OpenAI API.
 */
@Service
public class TestPilotAgent {

    private static final Logger log = LoggerFactory.getLogger(TestPilotAgent.class);

    private final RestClient openAiRestClient;
    private final ObjectMapper objectMapper;
    private final String model;

    public TestPilotAgent(RestClient openAiRestClient,
                           ObjectMapper objectMapper,
                           @Value("${openai.model:gpt-4o-mini}") String model) {
        this.openAiRestClient = openAiRestClient;
        this.objectMapper = objectMapper;
        this.model = model;
    }

    // ------------------------------------------------------------------
    // 1. Test planning
    // ------------------------------------------------------------------

    /**
     * Asks the AI whether a class needs tests and, if so, what those
     * tests should cover.
     */
    public TestPlan planTests(String className, String sourceCode, String existingTestSource) {
        String systemPrompt = "You are a senior Java engineer deciding what unit tests a class "
                + "needs. Reply with ONLY a JSON object, no markdown, no extra text, in exactly "
                + "this shape: "
                + "{\"className\":\"...\",\"shouldTest\":true,\"reason\":\"...\","
                + "\"numberOfTests\":3,\"scenarios\":[\"...\", \"...\"]}. "
                + "Recommend a meaningful, minimal number of tests - do not pad the count just "
                + "to look thorough. If the class has no real logic (e.g. a plain DTO with only "
                + "getters/setters), it is fine to set shouldTest to false.";

        String userPrompt = "Class name: " + className + "\n\n"
                + "Source code:\n" + sourceCode + "\n\n"
                + "Existing tests for this class (may be empty if none exist yet):\n"
                + (existingTestSource == null || existingTestSource.isBlank()
                        ? "(none)" : existingTestSource);

        String rawResponse = callChatCompletion(systemPrompt, userPrompt);
        return parseTestPlan(className, rawResponse);
    }

    /**
     * Parses the AI's JSON response into a TestPlan. Separated from
     * planTests() so it can be unit tested with a hardcoded sample
     * response, with no network call involved.
     */
    TestPlan parseTestPlan(String className, String rawAiResponse) {
        try {
            JsonNode node = objectMapper.readTree(extractJsonObject(rawAiResponse));

            String parsedClassName = node.path("className").asText(className);
            boolean shouldTest = node.path("shouldTest").asBoolean(true);
            String reason = node.path("reason").asText("");
            int numberOfTests = node.path("numberOfTests").asInt(0);

            List<String> scenarios = new ArrayList<>();
            for (JsonNode scenarioNode : node.path("scenarios")) {
                scenarios.add(scenarioNode.asText());
            }

            return new TestPlan(parsedClassName, shouldTest, reason, numberOfTests, scenarios);

        } catch (Exception e) {
            throw new TestPilotException(
                    "Could not understand the AI's test plan for " + className
                            + ". Raw response was:\n" + rawAiResponse, e);
        }
    }

    // ------------------------------------------------------------------
    // 2. Test generation
    // ------------------------------------------------------------------

    /**
     * Asks the AI to write a complete JUnit 5 test class for one class,
     * following the plan produced by planTests().
     */
    public String generateTests(String className, String packageName,
                                 String sourceCode, TestPlan testPlan) {
        String systemPrompt = "You are a senior Java engineer writing JUnit 5 tests. Use Mockito "
                + "for dependencies where needed. Reply with ONLY the complete Java source code "
                + "for the test class - no markdown fences, no explanation before or after.";

        String userPrompt = "Write a JUnit 5 test class named " + className + "Test "
                + "in package " + packageName + ".\n\n"
                + "Test these scenarios: " + testPlan.getScenarios() + "\n\n"
                + "Class under test:\n" + sourceCode;

        String rawResponse = callChatCompletion(systemPrompt, userPrompt);
        return stripCodeFences(rawResponse);
    }

    // ------------------------------------------------------------------
    // 3. Test repair
    // ------------------------------------------------------------------

    /**
     * Asks the AI to fix a generated test class that failed when we
     * ran it, given the original code, the failing test, and what
     * "mvn test" printed out.
     */
    public String repairTests(String originalSourceCode, String failingTestSource, String testOutput) {
        String systemPrompt = "You are a senior Java engineer fixing a broken JUnit 5 test. "
                + "The test itself is what should change - do not rewrite the production class. "
                + "Reply with ONLY the complete, corrected Java source code for the test class - "
                + "no markdown fences, no explanation before or after.";

        String userPrompt = "Production class:\n" + originalSourceCode + "\n\n"
                + "Failing test class:\n" + failingTestSource + "\n\n"
                + "Output from running the test:\n" + testOutput;

        String rawResponse = callChatCompletion(systemPrompt, userPrompt);
        return stripCodeFences(rawResponse);
    }

    // ------------------------------------------------------------------
    // Shared helpers
    // ------------------------------------------------------------------

    /**
     * The one method that actually calls the OpenAI Chat Completions
     * API. Everything above this line only builds prompts and parses
     * results - this is the only network call in the whole class.
     */
    private String callChatCompletion(String systemPrompt, String userPrompt) {
        Map<String, Object> requestBody = Map.of(
                "model", model,
                "temperature", 0.2,
                "messages", List.of(
                        Map.of("role", "system", "content", systemPrompt),
                        Map.of("role", "user", "content", userPrompt)
                )
        );

        log.info("Calling OpenAI ({}), prompt length {} characters", model, userPrompt.length());

        try {
            JsonNode response = openAiRestClient.post()
                    .uri("/chat/completions")
                    .body(requestBody)
                    .retrieve()
                    .body(JsonNode.class);

            String content = extractMessageContent(response);
            log.info("OpenAI replied with {} characters", content.length());
            return content;

        } catch (Exception e) {
            log.error("Call to the OpenAI API failed: {}", e.getMessage());
            throw new TestPilotException("Call to the OpenAI API failed: " + e.getMessage(), e);
        }
    }

    /**
     * Pulls the assistant's reply text out of a raw OpenAI chat
     * completion response. Separated out so it can be unit tested
     * with a hardcoded sample JSON response, with no network call.
     */
    static String extractMessageContent(JsonNode chatCompletionResponse) {
        return chatCompletionResponse
                .path("choices").path(0)
                .path("message").path("content")
                .asText("");
    }

    /**
     * Some models wrap JSON answers in explanatory text or markdown
     * fences even when told not to. This grabs everything from the
     * first "{" to the matching last "}", which is good enough for
     * our controlled prompts without needing a real JSON-repair library.
     */
    static String extractJsonObject(String rawResponse) {
        int start = rawResponse.indexOf('{');
        int end = rawResponse.lastIndexOf('}');
        if (start == -1 || end == -1 || end < start) {
            throw new IllegalArgumentException("No JSON object found in AI response");
        }
        return rawResponse.substring(start, end + 1);
    }

    /**
     * Strips ```java / ``` markdown code fences from around generated
     * source code, if the AI added them despite being asked not to.
     */
    static String stripCodeFences(String rawResponse) {
        String trimmed = rawResponse.trim();
        if (trimmed.startsWith("```")) {
            int firstNewline = trimmed.indexOf('\n');
            trimmed = firstNewline == -1 ? "" : trimmed.substring(firstNewline + 1);
        }
        if (trimmed.endsWith("```")) {
            trimmed = trimmed.substring(0, trimmed.length() - 3);
        }
        return trimmed.trim();
    }
}
