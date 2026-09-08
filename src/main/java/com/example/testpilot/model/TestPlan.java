package com.example.testpilot.model;

import java.util.List;

/**
 * The AI's decision about ONE class: should we write tests for it,
 * and if so, what should those tests cover?
 *
 * This is built from the AI's JSON response in TestPilotAgent, so its
 * fields intentionally mirror the JSON shape we ask the AI to return.
 */
public class TestPlan {

    private final String className;
    private final boolean shouldTest;
    private final String reason;
    private final int numberOfTests;
    private final List<String> scenarios;

    public TestPlan(String className, boolean shouldTest, String reason,
                     int numberOfTests, List<String> scenarios) {
        this.className = className;
        this.shouldTest = shouldTest;
        this.reason = reason;
        this.numberOfTests = numberOfTests;
        this.scenarios = scenarios;
    }

    public String getClassName() {
        return className;
    }

    public boolean isShouldTest() {
        return shouldTest;
    }

    public String getReason() {
        return reason;
    }

    public int getNumberOfTests() {
        return numberOfTests;
    }

    public List<String> getScenarios() {
        return scenarios;
    }

    @Override
    public String toString() {
        return "TestPlan{className='" + className + "', shouldTest=" + shouldTest
                + ", numberOfTests=" + numberOfTests + ", scenarios=" + scenarios + "}";
    }
}
