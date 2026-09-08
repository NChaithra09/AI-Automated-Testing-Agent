package com.example.testpilot.controller;

import com.example.testpilot.model.AnalysisResult;
import com.example.testpilot.model.PipelineStatus;
import com.example.testpilot.service.TestPilotPipelineService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * The REST API for TestPilot. This controller does not contain any
 * pipeline logic itself - it just starts the pipeline and reports on
 * its progress, delegating everything else to TestPilotPipelineService.
 */
@RestController
public class TestPilotController {

    private final TestPilotPipelineService testPilotPipelineService;

    public TestPilotController(TestPilotPipelineService testPilotPipelineService) {
        this.testPilotPipelineService = testPilotPipelineService;
    }

    @PostMapping("/api/testpilot/start")
    public Map<String, String> start(@RequestBody StartTestingRequest request) {
        testPilotPipelineService.startPipeline(request.repositoryUrl());
        return Map.of("status", "STARTED", "message", "TestPilot started");
    }

    /**
     * Everything the UI needs to render a live "what's happening right
     * now" view: the current phase, which class (if any) is currently
     * being worked on and how far through the list we are, and the
     * running totals so far.
     */
    @GetMapping("/api/testpilot/status")
    public Map<String, Object> status() {
        PipelineStatus status = testPilotPipelineService.getStatus();
        AnalysisResult result = testPilotPipelineService.getResult();

        return Map.ofEntries(
                Map.entry("status", status.name()),
                Map.entry("classesFound", result.getClassesFound()),
                Map.entry("currentClassName", testPilotPipelineService.getCurrentClassName()),
                Map.entry("currentClassIndex", testPilotPipelineService.getCurrentClassIndex()),
                Map.entry("totalClasses", testPilotPipelineService.getTotalClassesToProcess()),
                Map.entry("testsGenerated", result.getTestsGenerated()),
                Map.entry("testsPassed", result.getTestsPassed()),
                Map.entry("testsFailed", result.getTestsFailed()),
                Map.entry("testsRepaired", result.getTestsRepaired()),
                Map.entry("manualReviewCount", result.getManualReviewCount())
        );
    }

    @GetMapping("/api/testpilot/result")
    public AnalysisResult result() {
        return testPilotPipelineService.getResult();
    }
}
