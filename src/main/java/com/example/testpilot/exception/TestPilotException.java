package com.example.testpilot.exception;

/**
 * General-purpose unchecked exception for TestPilot pipeline failures
 * that are not specifically about cloning (see RepositoryCloneException):
 * AI calls, running Maven, Git operations, or the GitHub API.
 *
 * Using one shared exception type for these keeps error handling in
 * the controller simple - see GlobalExceptionHandler.
 */
public class TestPilotException extends RuntimeException {

    public TestPilotException(String message) {
        super(message);
    }

    public TestPilotException(String message, Throwable cause) {
        super(message, cause);
    }
}
