package com.intellistock.config;

import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;

/**
 * Configures HTTP client beans used by Spring Boot to communicate with the Python FastAPI ML service.
 */
@Configuration
public class RestClientConfig {

    @Bean
    public RestTemplate mlRestTemplate(RestTemplateBuilder builder) {
        return builder
            .connectTimeout(Duration.ofSeconds(10))
            .readTimeout(Duration.ofSeconds(300))
            .build();
    }
}
