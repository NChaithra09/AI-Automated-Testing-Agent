package com.example.testpilot;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the TestPilot application.
 *
 * Running this class starts an embedded web server (Spring Boot's
 * default is Tomcat) and wires together every class annotated with
 * @Service, @RestController, @Component, etc. This is standard
 * Spring Boot bootstrapping - nothing custom happens here.
 */
@SpringBootApplication
public class TestPilotApplication {

    public static void main(String[] args) {
        SpringApplication.run(TestPilotApplication.class, args);
    }
}
