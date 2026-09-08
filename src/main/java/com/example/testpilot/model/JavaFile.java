package com.example.testpilot.model;

/**
 * Holds everything we know about one Java source file we found while
 * analyzing a cloned repository: where it lives, what class it
 * defines, and its full source code.
 *
 * This is a plain DTO (data transfer object) - just fields, a
 * constructor, and getters. No logic lives here on purpose: reading
 * files is CodeAnalyzerService's job, not this class's.
 */
public class JavaFile {

    private final String relativePath;
    private final String className;
    private final String sourceCode;

    public JavaFile(String relativePath, String className, String sourceCode) {
        this.relativePath = relativePath;
        this.className = className;
        this.sourceCode = sourceCode;
    }

    public String getRelativePath() {
        return relativePath;
    }

    public String getClassName() {
        return className;
    }

    public String getSourceCode() {
        return sourceCode;
    }

    @Override
    public String toString() {
        return "JavaFile{className='" + className + "', relativePath='" + relativePath + "'}";
    }
}
