package com.example.testpilot.service;

import com.example.testpilot.model.JavaFile;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Walks a cloned repository on disk and collects every Java source
 * file worth analyzing, along with the class name it defines.
 *
 * For this first version we deliberately do NOT use a real Java
 * parser / AST library. That would be more "correct", but much harder
 * to explain and debug. Instead we use a simple, readable approach:
 * read each .java file as plain text, then use one regular expression
 * to pull out the class/interface/enum name. This is good enough for
 * TestPilot's purposes (deciding what to send to the AI) and keeps
 * the code approachable.
 */
@Service
public class CodeAnalyzerService {

    // Matches things like "public class Foo", "class Foo", "public
    // final class Foo", "interface Foo", "enum Foo", "record Foo".
    // Group 2 is the name we actually want.
    private static final Pattern TYPE_DECLARATION_PATTERN =
            Pattern.compile("\\b(?:public\\s+)?(?:final\\s+)?(?:abstract\\s+)?" +
                    "(class|interface|enum|record)\\s+(\\w+)");

    /**
     * Finds every relevant .java file under repositoryPath and returns
     * one JavaFile per file, containing its class name and full source.
     *
     * @param repositoryPath the local folder RepositoryService cloned into
     */
    public List<JavaFile> analyzeRepository(String repositoryPath) {
        Path repositoryRoot = Path.of(repositoryPath);
        List<JavaFile> javaFiles = new ArrayList<>();

        try (Stream<Path> allFiles = Files.walk(repositoryRoot)) {
            List<Path> javaSourceFiles = allFiles
                    .filter(Files::isRegularFile)
                    .filter(this::isJavaFile)
                    .filter(this::isNotIgnored)
                    .toList();

            for (Path file : javaSourceFiles) {
                readJavaFile(repositoryRoot, file).ifPresent(javaFiles::add);
            }
        } catch (IOException e) {
            throw new UncheckedIOException("Could not walk repository at " + repositoryPath, e);
        }

        return javaFiles;
    }

    private boolean isJavaFile(Path path) {
        return path.toString().endsWith(".java");
    }

    /**
     * Skips folders we never want to analyze:
     * - target/ (or build/) - compiled output and generated code, not
     *   source we wrote
     * - .git/ - Git's internal metadata, never source code
     * - src/test/... - these are existing tests, not classes we want
     *   the AI to plan new tests for (TestPlannerService will look at
     *   these separately later, to see what tests already exist)
     */
    private boolean isNotIgnored(Path path) {
        String pathAsText = path.toString().replace('\\', '/');
        return !pathAsText.contains("/target/")
                && !pathAsText.contains("/build/")
                && !pathAsText.contains("/.git/")
                && !pathAsText.contains("/src/test/");
    }

    /**
     * Reads one Java file and figures out the class name it declares.
     * Files where we can't find a class/interface/enum/record name
     * (for example, package-info.java) are skipped - there is nothing
     * useful for the AI to test in them.
     */
    private java.util.Optional<JavaFile> readJavaFile(Path repositoryRoot, Path file) {
        try {
            String sourceCode = Files.readString(file);
            String className = extractClassName(sourceCode);

            if (className == null) {
                return java.util.Optional.empty();
            }

            String relativePath = repositoryRoot.relativize(file).toString();
            return java.util.Optional.of(new JavaFile(relativePath, className, sourceCode));

        } catch (IOException e) {
            // A single unreadable file (permissions, odd encoding, etc.)
            // should not fail the whole analysis - just skip it.
            return java.util.Optional.empty();
        }
    }

    private String extractClassName(String sourceCode) {
        Matcher matcher = TYPE_DECLARATION_PATTERN.matcher(sourceCode);
        if (matcher.find()) {
            return matcher.group(2);
        }
        return null;
    }
}
