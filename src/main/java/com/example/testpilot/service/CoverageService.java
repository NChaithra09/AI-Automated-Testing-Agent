package com.example.testpilot.service;

import com.example.testpilot.exception.TestPilotException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Measures test coverage of the target repository using JaCoCo.
 *
 * Rather than editing the target repository's own pom.xml to add the
 * JaCoCo plugin (risky - it is not our project, and we should not
 * modify its build setup), we run JaCoCo's goals directly by their
 * full Maven coordinates. Maven downloads the plugin the first time
 * and runs it as if it had been declared in the pom - no pom.xml
 * changes required.
 */
@Service
public class CoverageService {

    private static final Logger log = LoggerFactory.getLogger(CoverageService.class);

    private static final String JACOCO_PLUGIN_COORDINATES = "org.jacoco:jacoco-maven-plugin:0.8.12";

    private final int coverageTimeoutSeconds;

    public CoverageService(@Value("${coverage.timeout.seconds:600}") int coverageTimeoutSeconds) {
        this.coverageTimeoutSeconds = coverageTimeoutSeconds;
    }

    /**
     * Runs the tests with JaCoCo attached and generates a coverage
     * report, then returns the overall line coverage as a percentage
     * (0-100). Returns 0.0 if no coverage data could be produced (for
     * example, a repository with no tests at all).
     */
    public double measureLineCoveragePercent(String repositoryPath) {
        runJacoco(repositoryPath);
        Path csvReportPath = Path.of(repositoryPath, "target", "site", "jacoco", "jacoco.csv");

        if (!Files.exists(csvReportPath)) {
            log.warn("No JaCoCo report found at {} - reporting 0% coverage. This usually means "
                    + "'mvn test' failed before JaCoCo could run (check the log lines just above "
                    + "this one for the real error).", csvReportPath);
            return 0.0;
        }

        try {
            List<String> csvLines = Files.readAllLines(csvReportPath);
            double percent = parseLineCoveragePercent(csvLines);
            log.info("Parsed JaCoCo report at {}: {}% line coverage", csvReportPath, percent);
            return percent;
        } catch (IOException e) {
            throw new TestPilotException("Could not read JaCoCo report at " + csvReportPath, e);
        }
    }

    private void runJacoco(String repositoryPath) {
        ProcessBuilder processBuilder = new ProcessBuilder(
                "mvn",
                JACOCO_PLUGIN_COORDINATES + ":prepare-agent",
                "test",
                JACOCO_PLUGIN_COORDINATES + ":report",
                "-B");
        processBuilder.directory(new File(repositoryPath));
        processBuilder.redirectErrorStream(true);

        log.info("Running JaCoCo in {}", repositoryPath);

        try {
            Process process = processBuilder.start();
            String output = new String(process.getInputStream().readAllBytes());

            boolean finishedInTime = process.waitFor(coverageTimeoutSeconds, TimeUnit.SECONDS);
            if (!finishedInTime) {
                process.destroyForcibly();
                throw new TestPilotException(
                        "JaCoCo did not finish within " + coverageTimeoutSeconds + " seconds");
            }
            // Note: we deliberately do not check the exit code here.
            // Even if some tests fail, JaCoCo still writes a coverage
            // report for whatever code DID run, which is still useful.
            if (process.exitValue() != 0) {
                String tail = output.length() > 1000 ? output.substring(output.length() - 1000) : output;
                log.warn("JaCoCo/mvn exited with code {}. Last part of the output:\n{}",
                        process.exitValue(), tail);
            }

        } catch (IOException e) {
            throw new TestPilotException("Could not run JaCoCo. Is Maven installed?", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new TestPilotException("JaCoCo run was interrupted", e);
        }
    }

    /**
     * JaCoCo's jacoco.csv has one row per class, with these columns
     * (0-indexed): GROUP, PACKAGE, CLASS, INSTRUCTION_MISSED,
     * INSTRUCTION_COVERED, BRANCH_MISSED, BRANCH_COVERED,
     * LINE_MISSED, LINE_COVERED, ... We sum LINE_MISSED and
     * LINE_COVERED across every row to get overall line coverage.
     *
     * Separated from measureLineCoveragePercent() so it can be unit
     * tested with a small hardcoded sample CSV, with no need to
     * actually run Maven or JaCoCo.
     */
    static double parseLineCoveragePercent(List<String> csvLines) {
        int totalLinesMissed = 0;
        int totalLinesCovered = 0;

        for (int i = 1; i < csvLines.size(); i++) { // row 0 is the header
            String[] columns = csvLines.get(i).split(",", -1);
            if (columns.length < 9) {
                continue;
            }
            totalLinesMissed += Integer.parseInt(columns[7].trim());
            totalLinesCovered += Integer.parseInt(columns[8].trim());
        }

        int totalLines = totalLinesMissed + totalLinesCovered;
        if (totalLines == 0) {
            return 0.0;
        }

        return (totalLinesCovered * 100.0) / totalLines;
    }
}
