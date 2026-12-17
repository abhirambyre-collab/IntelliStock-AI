package com.intellistock;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that Spring Boot serves all Phase 3 frontend pages and static assets.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class StaticPagesTest {

    @Autowired
    private TestRestTemplate restTemplate;

    @Test
    void shouldServeAllFrontendPagesAndAssets() {
        List<String> paths = List.of(
            "/",
            "/index.html",
            "/upload.html",
            "/analytics.html",
            "/forecasting.html",
            "/restocking.html",
            "/anomalies.html",
            "/reports.html",
            "/css/styles.css",
            "/js/api.js",
            "/js/layout.js",
            "/js/upload.js",
            "/js/analytics.js",
            "/js/dashboard.js",
            "/js/forecasting.js",
            "/js/restocking.js",
            "/js/anomalies.js",
            "/js/reports.js"
        );

        for (String path : paths) {
            ResponseEntity<String> response = restTemplate.getForEntity(path, String.class);
            assertThat(response.getStatusCode())
                .as("HTTP status for " + path)
                .isEqualTo(HttpStatus.OK);
            assertThat(response.getBody()).isNotBlank();
        }
    }
}
