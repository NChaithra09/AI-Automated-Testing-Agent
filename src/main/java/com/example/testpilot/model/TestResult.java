package com.example.testpilot.model;

/**
 * The outcome of running "mvn test" once against the target repository.
 */
public class TestResult {

    private final boolean passed;
    private final int totalTests;
    private final int failedTests;
    private final String output;

    public TestResult(boolean passed, int totalTests, int failedTests, String output) {
        this.passed = passed;
        this.totalTests = totalTests;
        this.failedTests = failedTests;
        this.output = output;
    }

    public boolean isPassed() {
        return passed;
    }

    public int getTotalTests() {
        return totalTests;
    }

    public int getFailedTests() {
        return failedTests;
    }

    public String getOutput() {
        return output;
    }

    @Override
    public String toString() {
        return "TestResult{passed=" + passed + ", totalTests=" + totalTests
                + ", failedTests=" + failedTests + "}";
    }
}
