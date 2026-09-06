package com.example.testpilot.exception;

/**
 * Thrown when TestPilot is unable to clone a GitHub repository.
 *
 * This is a plain "unchecked" exception (it extends RuntimeException),
 * which is the simplest form of custom exception in Java: callers are
 * not forced to catch it, but it still carries a clear, specific name
 * and message that shows up in logs and stack traces.
 */
public class RepositoryCloneException extends RuntimeException {

    public RepositoryCloneException(String message) {
        super(message);
    }

    public RepositoryCloneException(String message, Throwable cause) {
        super(message, cause);
    }
}
