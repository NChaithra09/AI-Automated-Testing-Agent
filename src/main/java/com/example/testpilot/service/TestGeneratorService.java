package com.example.testpilot.service;

import com.example.testpilot.exception.TestPilotException;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes the Java source code the AI generated (as a String, from
 * TestPilotAgent) and saves it as a real .java file inside the target
 * repository's src/test/java folder - in the same package as the
 * class it tests, exactly the way a developer would place it by hand.
 *
 * This class never touches production code (anything under
 * src/main/...) - it only ever writes into src/test/java/...
 */
@Service
public class TestGeneratorService {

    private static final Pattern PACKAGE_DECLARATION_PATTERN =
            Pattern.compile("package\\s+([\\w.]+)\\s*;");

    /**
     * Writes testSourceCode to
     * {repositoryPath}/src/test/java/{package-as-folders}/{className}Test.java
     * creating any missing folders along the way, and returns the
     * path it wrote to.
     */
    public Path writeTestFile(String repositoryPath, String packageName,
                               String className, String testSourceCode) {
        Path testFilePath = buildTestFilePath(repositoryPath, packageName, className);

        try {
            Files.createDirectories(testFilePath.getParent());
            Files.writeString(testFilePath, testSourceCode);
            return testFilePath;
        } catch (IOException e) {
            throw new TestPilotException("Could not write generated test to " + testFilePath, e);
        }
    }

    Path buildTestFilePath(String repositoryPath, String packageName, String className) {
        String packageAsFolders = packageName.replace('.', '/');
        return Path.of(repositoryPath, "src", "test", "java", packageAsFolders, className + "Test.java");
    }

    /**
     * Reads the "package x.y.z;" line out of a class's source code.
     * Returns an empty string (the default/unnamed package) if none
     * is found, which is unusual but should not crash the pipeline.
     */
    public String extractPackageName(String sourceCode) {
        Matcher matcher = PACKAGE_DECLARATION_PATTERN.matcher(sourceCode);
        if (matcher.find()) {
            return matcher.group(1);
        }
        return "";
    }
}
