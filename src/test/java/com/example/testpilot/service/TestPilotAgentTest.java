package com.example.testpilot.service;

import com.example.testpilot.model.TestPlan;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * These tests never call the real OpenAI API - they check the pure
 * text-processing logic (parsing JSON out of an AI reply, stripping
 * markdown fences) using hardcoded sample text, exactly as if the AI
 * had already answered.
 */
class TestPilotAgentTest {

    // RestClient is never used by the methods under test here, so
    // passing null is safe.
    private final TestPilotAgent testPilotAgent =
            new TestPilotAgent(null, new ObjectMapper(), "gpt-4o-mini");

    @Test
    void parsesACleanJsonTestPlan() {
        String aiResponse = """
                {"className":"UserService","shouldTest":true,"reason":"has business logic",
                "numberOfTests":3,"scenarios":["create user","user not found","invalid input"]}
                """;

        TestPlan plan = testPilotAgent.parseTestPlan("UserService", aiResponse);

        assertEquals("UserService", plan.getClassName());
        assertTrue(plan.isShouldTest());
        assertEquals(3, plan.getNumberOfTests());
        assertEquals(3, plan.getScenarios().size());
    }

    @Test
    void parsesJsonEvenWhenTheAiAddsExtraTextAroundIt() {
        String aiResponse = "Sure, here is the plan:\n"
                + "{\"className\":\"OrderService\",\"shouldTest\":false,\"reason\":\"plain DTO\","
                + "\"numberOfTests\":0,\"scenarios\":[]}\n"
                + "Let me know if you need anything else!";

        TestPlan plan = testPilotAgent.parseTestPlan("OrderService", aiResponse);

        assertFalse(plan.isShouldTest());
        assertEquals(0, plan.getNumberOfTests());
    }

    @Test
    void stripsMarkdownCodeFencesFromGeneratedCode() {
        String withFences = "```java\npublic class FooTest {}\n```";
        assertEquals("public class FooTest {}", TestPilotAgent.stripCodeFences(withFences));
    }

    @Test
    void leavesPlainCodeUntouchedWhenThereAreNoFences() {
        String plainCode = "public class FooTest {}";
        assertEquals("public class FooTest {}", TestPilotAgent.stripCodeFences(plainCode));
    }

    @Test
    void extractsTheAssistantMessageFromARawOpenAiResponse() throws Exception {
        String sampleOpenAiResponse = """
                {
                  "id": "chatcmpl-123",
                  "choices": [
                    { "message": { "role": "assistant", "content": "public class FooTest {}" } }
                  ]
                }
                """;
        ObjectMapper objectMapper = new ObjectMapper();
        JsonNode responseNode = objectMapper.readTree(sampleOpenAiResponse);

        String content = TestPilotAgent.extractMessageContent(responseNode);

        assertEquals("public class FooTest {}", content);
    }
}
