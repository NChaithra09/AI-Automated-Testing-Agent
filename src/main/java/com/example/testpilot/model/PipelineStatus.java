package com.example.testpilot.model;

/**
 * Every stage the pipeline passes through for one run, in order.
 * The UI polls GET /api/testpilot/status and shows whichever of these
 * is current, so the user can see progress instead of staring at a
 * blank screen while everything runs in the background.
 */
public enum PipelineStatus {
    IDLE,
    CLONING,
    ANALYZING,
    PLANNING_TESTS,
    GENERATING_TESTS,
    RUNNING_TESTS,
    REPAIRING_TESTS,
    MEASURING_COVERAGE,
    CREATING_BRANCH,
    PUSHING,
    CREATING_PULL_REQUEST,
    COMPLETED,
    FAILED
}
