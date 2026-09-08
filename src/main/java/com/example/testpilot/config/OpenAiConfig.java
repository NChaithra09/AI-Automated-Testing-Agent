package com.example.testpilot.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestClient;

/**
 * Builds one shared RestClient (Spring's modern, simple HTTP client)
 * pre-configured to talk to the OpenAI API: correct base URL and the
 * Authorization header already attached.
 *
 * Centralizing this here means TestPilotAgent doesn't need to know
 * anything about how the API key gets attached - it just asks Spring
 * for an OpenAiRestClient bean and uses it.
 */
@Configuration
public class OpenAiConfig {

    @Bean
    public RestClient openAiRestClient(@Value("${openai.api.key:}") String apiKey) {
        return RestClient.builder()
                .baseUrl("https://api.openai.com/v1")
                .defaultHeader("Authorization", "Bearer " + apiKey)
                .defaultHeader("Content-Type", "application/json")
                .build();
    }
}
