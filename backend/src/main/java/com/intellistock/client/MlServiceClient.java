package com.intellistock.client;

import com.intellistock.dto.MlAnomalyResponse;
import com.intellistock.dto.MlForecastRequest;
import com.intellistock.dto.MlForecastResponse;
import com.intellistock.dto.MlRestockResponse;
import com.intellistock.exception.MlServiceException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.client.RestTemplate;

import java.util.Map;

/**
 * HTTP client coordinating requests from Spring Boot to the Python FastAPI ML microservice.
 */
@Component
public class MlServiceClient {

    private final RestTemplate restTemplate;
    private final String mlBaseUrl;

    public MlServiceClient(
        RestTemplate mlRestTemplate,
        @Value("${intellistock.ml.base-url:http://localhost:8000}") String mlBaseUrl
    ) {
        this.restTemplate = mlRestTemplate;
        this.mlBaseUrl = mlBaseUrl.endsWith("/") ? mlBaseUrl.substring(0, mlBaseUrl.length() - 1) : mlBaseUrl;
    }

    @SuppressWarnings("unchecked")
    public Map<String, Object> checkHealth() {
        try {
            ResponseEntity<Map> response = restTemplate.getForEntity(mlBaseUrl + "/health", Map.class);
            return response.getBody();
        } catch (ResourceAccessException ex) {
            throw new MlServiceException(
                "Python ML service is unreachable at " + mlBaseUrl + ". Please start FastAPI (uvicorn).", ex
            );
        } catch (RestClientResponseException ex) {
            throw new MlServiceException(
                "Python ML service health check failed with status " + ex.getStatusCode().value() + ".", ex
            );
        }
    }

    public MlForecastResponse requestForecasts(MlForecastRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<MlForecastRequest> entity = new HttpEntity<>(request, headers);

        try {
            ResponseEntity<MlForecastResponse> response = restTemplate.postForEntity(
                mlBaseUrl + "/api/ml/forecast",
                entity,
                MlForecastResponse.class
            );
            MlForecastResponse body = response.getBody();
            if (body == null || body.getForecasts() == null) {
                throw new MlServiceException("Python ML service returned an empty forecast response.");
            }
            return body;
        } catch (ResourceAccessException ex) {
            throw new MlServiceException(
                "Python ML service is unreachable at " + mlBaseUrl + ". Please verify FastAPI is running on port 8000.", ex
            );
        } catch (RestClientResponseException ex) {
            throw new MlServiceException(
                "Python ML service rejected the forecast request (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString(), ex
            );
        }
    }

    public MlRestockResponse requestRestockRecommendations(MlForecastRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<MlForecastRequest> entity = new HttpEntity<>(request, headers);

        try {
            ResponseEntity<MlRestockResponse> response = restTemplate.postForEntity(
                mlBaseUrl + "/api/ml/restock",
                entity,
                MlRestockResponse.class
            );
            MlRestockResponse body = response.getBody();
            if (body == null || body.getRecommendations() == null) {
                throw new MlServiceException("Python ML service returned an empty restock response.");
            }
            return body;
        } catch (ResourceAccessException ex) {
            throw new MlServiceException(
                "Python ML service is unreachable at " + mlBaseUrl + ". Please verify FastAPI is running on port 8000.", ex
            );
        } catch (RestClientResponseException ex) {
            throw new MlServiceException(
                "Python ML service rejected the restock request (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString(), ex
            );
        }
    }

    public MlAnomalyResponse requestAnomalies(MlForecastRequest request) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        HttpEntity<MlForecastRequest> entity = new HttpEntity<>(request, headers);

        try {
            ResponseEntity<MlAnomalyResponse> response = restTemplate.postForEntity(
                mlBaseUrl + "/api/ml/anomalies",
                entity,
                MlAnomalyResponse.class
            );
            MlAnomalyResponse body = response.getBody();
            if (body == null || body.getAnomalies() == null) {
                throw new MlServiceException("Python ML service returned an empty anomaly response.");
            }
            return body;
        } catch (ResourceAccessException ex) {
            throw new MlServiceException(
                "Python ML service is unreachable at " + mlBaseUrl + ". Please verify FastAPI is running on port 8000.", ex
            );
        } catch (RestClientResponseException ex) {
            throw new MlServiceException(
                "Python ML service rejected the anomaly request (" + ex.getStatusCode().value() + "): " + ex.getResponseBodyAsString(), ex
            );
        }
    }
}
