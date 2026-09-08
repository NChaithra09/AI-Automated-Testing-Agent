package com.example.testpilot.service;

import com.example.testpilot.model.TestResult;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TestRunnerServiceTest {

    @Test
    void parsesAPassingMavenSummary() {
        String sampleOutput = """
                [INFO] -------------------------------------------------------
                [INFO]  T E S T S
                [INFO] -------------------------------------------------------
                [INFO] Running com.example.UserServiceTest
                [INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
                [INFO]
                [INFO] Results :
                [INFO]
                [INFO] Tests run: 5, Failures: 0, Errors: 0, Skipped: 0
                [INFO]
                [INFO] BUILD SUCCESS
                """;

        TestResult result = TestRunnerService.parseSurefireOutput(sampleOutput);

        assertTrue(result.isPassed());
        assertEquals(5, result.getTotalTests());
        assertEquals(0, result.getFailedTests());
    }

    @Test
    void parsesAFailingMavenSummary() {
        String sampleOutput = """
                [INFO] Running com.example.UserServiceTest
                [ERROR] Tests run: 5, Failures: 1, Errors: 1, Skipped: 0
                [INFO] Results :
                [INFO] Tests run: 5, Failures: 1, Errors: 1, Skipped: 0
                [INFO] BUILD FAILURE
                """;

        TestResult result = TestRunnerService.parseSurefireOutput(sampleOutput);

        assertFalse(result.isPassed());
        assertEquals(5, result.getTotalTests());
        assertEquals(2, result.getFailedTests());
    }

    @Test
    void treatsAMissingSummaryAsACompilationFailure() {
        String sampleOutput = "[ERROR] COMPILATION ERROR : \n[ERROR] cannot find symbol";

        TestResult result = TestRunnerService.parseSurefireOutput(sampleOutput);

        assertFalse(result.isPassed());
        assertEquals(0, result.getTotalTests());
    }
}
