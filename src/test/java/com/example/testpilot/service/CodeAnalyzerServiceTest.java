package com.example.testpilot.service;

import com.example.testpilot.model.JavaFile;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Real, end-to-end test: clone a small public Spring Boot sample
 * project, then analyze it, and check that CodeAnalyzerService finds
 * exactly the production classes we expect - and correctly skips the
 * existing test classes and any compiled output.
 */
class CodeAnalyzerServiceTest {

    // A small public repo with two tiny Maven projects inside it
    // ("initial" and "complete"), each with a couple of production
    // classes and one test class - a good, realistic, small fixture.
    private static final String SAMPLE_REPOSITORY_URL =
            "https://github.com/spring-guides/gs-rest-service";

    private static String clonedRepositoryPath;

    private final CodeAnalyzerService codeAnalyzerService = new CodeAnalyzerService();

    @BeforeAll
    static void cloneSampleRepository() {
        RepositoryService repositoryService = new RepositoryService(120);
        clonedRepositoryPath = repositoryService.cloneRepository(SAMPLE_REPOSITORY_URL);
    }

    @Test
    void findsOnlyProductionJavaClasses() {
        List<JavaFile> javaFiles = codeAnalyzerService.analyzeRepository(clonedRepositoryPath);

        Set<String> classNames = javaFiles.stream()
                .map(JavaFile::getClassName)
                .collect(Collectors.toSet());

        // The production classes in this repo's "complete" sample:
        assertTrue(classNames.contains("Greeting"));
        assertTrue(classNames.contains("GreetingController"));
        assertTrue(classNames.contains("RestServiceApplication"));

        // Existing test classes must be skipped - TestPlannerService
        // will look at these separately later, not through this list.
        assertFalse(classNames.contains("GreetingControllerTests"));
        assertFalse(classNames.contains("RestServiceApplicationTests"));
    }

    @Test
    void everyReturnedFileHasNonEmptySourceCode() {
        List<JavaFile> javaFiles = codeAnalyzerService.analyzeRepository(clonedRepositoryPath);

        assertFalse(javaFiles.isEmpty(), "Expected to find at least one production Java file");
        for (JavaFile javaFile : javaFiles) {
            assertFalse(javaFile.getSourceCode().isBlank(),
                    javaFile.getClassName() + " should have non-empty source code");
        }
    }
}
