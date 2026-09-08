package com.example.testpilot.controller;

/**
 * The JSON body for POST /api/testpilot/start, e.g.
 * { "repositoryUrl": "https://github.com/user/project" }
 *
 * A Java record is a good fit here: this object only ever carries
 * data, with no behavior of its own - exactly what a record is for.
 */
public record StartTestingRequest(String repositoryUrl) {
}
