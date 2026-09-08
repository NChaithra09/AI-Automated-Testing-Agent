package com.example.testpilot.service;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CoverageServiceTest {

    @Test
    void computesOverallLineCoveragePercentAcrossAllClasses() {
        List<String> csvLines = List.of(
                "GROUP,PACKAGE,CLASS,INSTRUCTION_MISSED,INSTRUCTION_COVERED,BRANCH_MISSED,BRANCH_COVERED,LINE_MISSED,LINE_COVERED,COMPLEXITY_MISSED,COMPLEXITY_COVERED,METHOD_MISSED,METHOD_COVERED",
                "testpilot,com.example,UserService,10,40,2,8,5,45,1,4,1,3",
                "testpilot,com.example,OrderService,20,20,4,4,10,10,2,2,2,2"
        );

        // Total lines missed = 5 + 10 = 15, covered = 45 + 10 = 55, total = 70
        // 55 / 70 * 100 = ~78.57
        double coveragePercent = CoverageService.parseLineCoveragePercent(csvLines);

        assertEquals(78.57, coveragePercent, 0.1);
    }

    @Test
    void returnsZeroWhenThereIsNoCoverageData() {
        List<String> csvLines = List.of(
                "GROUP,PACKAGE,CLASS,INSTRUCTION_MISSED,INSTRUCTION_COVERED,BRANCH_MISSED,BRANCH_COVERED,LINE_MISSED,LINE_COVERED,COMPLEXITY_MISSED,COMPLEXITY_COVERED,METHOD_MISSED,METHOD_COVERED"
        );

        assertEquals(0.0, CoverageService.parseLineCoveragePercent(csvLines));
    }
}
