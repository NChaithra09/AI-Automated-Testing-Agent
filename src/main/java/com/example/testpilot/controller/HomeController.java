package com.example.testpilot.controller;

import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;

/**
 * Serves the one HTML page TestPilot has. Kept separate from
 * TestPilotController (which is a @RestController and only ever
 * returns JSON) so the two concerns - serving a web page vs. serving
 * a REST API - don't mix in one class.
 */
@Controller
public class HomeController {

    @GetMapping("/")
    public String home() {
        return "index";
    }
}
