package com.example.testpilot.service;

import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestGeneratorServiceTest {

    private final TestGeneratorService testGeneratorService = new TestGeneratorService();

    @Test
    void extractsThePackageNameFromSourceCode() {
        String sourceCode = "package com.example.testpilot.service;\n\npublic class Foo {}";
        assertEquals("com.example.testpilot.service", testGeneratorService.extractPackageName(sourceCode));
    }

    @Test
    void returnsEmptyStringWhenThereIsNoPackageDeclaration() {
        String sourceCode = "public class Foo {}";
        assertEquals("", testGeneratorService.extractPackageName(sourceCode));
    }

    @Test
    void buildsTheCorrectTestFilePathFromAPackageName() {
        Path path = testGeneratorService.buildTestFilePath(
                "/tmp/some-repo", "com.example.testpilot.service", "UserService");

        assertEquals(
                Path.of("/tmp/some-repo/src/test/java/com/example/testpilot/service/UserServiceTest.java"),
                path);
    }
}
