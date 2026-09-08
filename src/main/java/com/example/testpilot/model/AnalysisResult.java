package com.example.testpilot.model;

/**
 * The final summary of one whole TestPilot run - everything the UI
 * needs to show the user once (or while) the pipeline finishes.
 *
 * This is a plain, mutable "result holder": the pipeline fills in one
 * field at a time as each phase completes, so the status endpoint can
 * return partial progress while a run is still in flight.
 */
public class AnalysisResult {

    private int classesFound;
    private int classesSelectedForTesting;
    private int testsGenerated;
    private int testsPassed;
    private int testsFailed;
    private int testsRepaired;
    private int manualReviewCount;
    private double coverageBeforePercent;
    private double coverageAfterPercent;
    private String pullRequestUrl;
    private String errorMessage;

    public int getClassesFound() {
        return classesFound;
    }

    public void setClassesFound(int classesFound) {
        this.classesFound = classesFound;
    }

    public int getClassesSelectedForTesting() {
        return classesSelectedForTesting;
    }

    public void setClassesSelectedForTesting(int classesSelectedForTesting) {
        this.classesSelectedForTesting = classesSelectedForTesting;
    }

    public int getTestsGenerated() {
        return testsGenerated;
    }

    public void setTestsGenerated(int testsGenerated) {
        this.testsGenerated = testsGenerated;
    }

    public int getTestsPassed() {
        return testsPassed;
    }

    public void setTestsPassed(int testsPassed) {
        this.testsPassed = testsPassed;
    }

    public int getTestsFailed() {
        return testsFailed;
    }

    public void setTestsFailed(int testsFailed) {
        this.testsFailed = testsFailed;
    }

    public int getTestsRepaired() {
        return testsRepaired;
    }

    public void setTestsRepaired(int testsRepaired) {
        this.testsRepaired = testsRepaired;
    }

    public int getManualReviewCount() {
        return manualReviewCount;
    }

    public void setManualReviewCount(int manualReviewCount) {
        this.manualReviewCount = manualReviewCount;
    }

    public double getCoverageBeforePercent() {
        return coverageBeforePercent;
    }

    public void setCoverageBeforePercent(double coverageBeforePercent) {
        this.coverageBeforePercent = coverageBeforePercent;
    }

    public double getCoverageAfterPercent() {
        return coverageAfterPercent;
    }

    public void setCoverageAfterPercent(double coverageAfterPercent) {
        this.coverageAfterPercent = coverageAfterPercent;
    }

    public String getPullRequestUrl() {
        return pullRequestUrl;
    }

    public void setPullRequestUrl(String pullRequestUrl) {
        this.pullRequestUrl = pullRequestUrl;
    }

    public String getErrorMessage() {
        return errorMessage;
    }

    public void setErrorMessage(String errorMessage) {
        this.errorMessage = errorMessage;
    }
}
