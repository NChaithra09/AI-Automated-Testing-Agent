package com.example.testpilot.controller;

import com.example.testpilot.exception.RepositoryCloneException;
import com.example.testpilot.exception.TestPilotException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.util.Map;

/**
 * Catches exceptions thrown anywhere in the controller layer and
 * turns them into a simple, consistent JSON error response instead of
 * a raw stack trace - this is Spring's standard way of handling
 * errors in one place instead of wrapping every controller method in
 * its own try/catch.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> handleBadRequest(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("error", e.getMessage()));
    }

    @ExceptionHandler({RepositoryCloneException.class, TestPilotException.class})
    public ResponseEntity<Map<String, String>> handlePipelineFailure(RuntimeException e) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("error", e.getMessage()));
    }
}
