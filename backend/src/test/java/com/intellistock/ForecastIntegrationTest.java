package com.intellistock;

import com.intellistock.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestTemplate;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withException;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Phase 9 Spring Boot <-> FastAPI HTTP integration,
 * ForecastResult persistence in database, and ML service unavailability handling.
 */
@SpringBootTest
@AutoConfigureMockMvc
class ForecastIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private RestTemplate mlRestTemplate;

    @Autowired
    private DatasetRepository datasetRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SalesRecordRepository salesRecordRepository;

    @Autowired
    private ForecastResultRepository forecastResultRepository;

    @Autowired
    private RestockRecommendationRepository restockRepository;

    @Autowired
    private AnomalyRecordRepository anomalyRepository;

    @Autowired
    private DatasetProcessingHistoryRepository historyRepository;

    private MockRestServiceServer mockMlServer;

    @BeforeEach
    void setup() {
        cleanDb();
        mockMlServer = MockRestServiceServer.createServer(mlRestTemplate);
    }

    @AfterEach
    void cleanDb() {
        anomalyRepository.deleteAll();
        restockRepository.deleteAll();
        forecastResultRepository.deleteAll();
        historyRepository.deleteAll();
        salesRecordRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        datasetRepository.deleteAll();
    }

    @Test
    void shouldCallFastApiPersistForecastResultsAndExposeForecastEndpoint() throws Exception {
        Long datasetId = uploadAndProcessSampleCsv();

        String mlResponseJson = """
            {
              "dataset_id": %d,
              "product_count": 1,
              "warnings": [],
              "forecasts": [
                {
                  "product_code": "P101",
                  "product_name": "Basmati Rice 5kg",
                  "category": "Grocery",
                  "days_observed": 20,
                  "model_used": "RandomForestRegressor",
                  "mae": 1.85,
                  "rmse": 2.40,
                  "reliability_note": "Chronological 80/20 split evaluated cleanly.",
                  "historical_series": [
                    {"date": "2026-01-01", "actual_qty": 25.0}
                  ],
                  "horizons": [
                    {
                      "horizon_days": 7,
                      "predicted_total_demand": 182.0,
                      "predicted_daily_avg": 26.0,
                      "daily_predictions": [
                        {"date": "2026-01-21", "predicted_qty": 26.0}
                      ]
                    },
                    {
                      "horizon_days": 30,
                      "predicted_total_demand": 780.0,
                      "predicted_daily_avg": 26.0,
                      "daily_predictions": [
                        {"date": "2026-01-21", "predicted_qty": 26.0}
                      ]
                    }
                  ]
                }
              ]
            }
            """.formatted(datasetId);

        String restockResponseJson = """
            {
              "dataset_id": %d,
              "product_count": 1,
              "items_needing_restock": 1,
              "recommendations": [
                {
                  "product_code": "P101",
                  "product_name": "Basmati Rice 5kg",
                  "category": "Grocery",
                  "current_stock": 92,
                  "predicted_demand_7d": 182.0,
                  "predicted_demand_30d": 780.0,
                  "avg_daily_demand": 26.0,
                  "supplier_lead_time": 5,
                  "expected_lead_time_demand": 130.0,
                  "safety_stock": 32.5,
                  "reorder_point": 162.5,
                  "target_stock_level": 526.5,
                  "recommended_order_qty": 435,
                  "stock_status": "Critical Stock",
                  "explanation": "Current stock (92) is below expected lead-time demand (130.0)."
                }
              ]
            }
            """.formatted(datasetId);

        String anomalyResponseJson = """
            {
              "dataset_id": %d,
              "product_count": 1,
              "total_anomalies": 0,
              "spike_count": 0,
              "drop_count": 0,
              "anomalies": []
            }
            """.formatted(datasetId);

        mockMlServer.expect(requestTo("http://localhost:8000/api/ml/forecast"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(mlResponseJson, MediaType.APPLICATION_JSON));

        mockMlServer.expect(requestTo("http://localhost:8000/api/ml/restock"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(restockResponseJson, MediaType.APPLICATION_JSON));

        mockMlServer.expect(requestTo("http://localhost:8000/api/ml/anomalies"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(anomalyResponseJson, MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/datasets/" + datasetId + "/analyze"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.analyzed", is(true)))
            .andExpect(jsonPath("$.datasetStatus", is("ANALYZED")))
            .andExpect(jsonPath("$.productCount", is(1)))
            .andExpect(jsonPath("$.forecasts", hasSize(2)))
            .andExpect(jsonPath("$.forecasts[0].modelUsed", is("RandomForestRegressor")))
            .andExpect(jsonPath("$.forecasts[0].mae", is(1.85)));

        mockMlServer.verify();
        assertThat(forecastResultRepository.findByDatasetIdOrderByProductProductNameAscHorizonDaysAsc(datasetId))
            .hasSize(2);

        // Verify GET /api/forecast/{datasetId}?horizon=7 reads from database with exact numeric fields
        mockMvc.perform(get("/api/forecast/" + datasetId).param("horizon", "7"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.analyzed", is(true)))
            .andExpect(jsonPath("$.forecasts", hasSize(1)))
            .andExpect(jsonPath("$.forecasts[0].horizonDays", is(7)))
            .andExpect(jsonPath("$.forecasts[0].predictedTotalDemand", is(182.0)))
            .andExpect(jsonPath("$.forecasts[0].historicalSeries", hasSize(2)))
            .andExpect(jsonPath("$.forecasts[0].historicalSeries[0].actual_qty", is(25.0)))
            .andExpect(jsonPath("$.forecasts[0].dailyPredictions[0].predicted_qty", is(26.0)));
    }

    @Test
    void shouldReturn503WhenPythonMlServiceIsUnreachable() throws Exception {
        Long datasetId = uploadAndProcessSampleCsv();

        mockMlServer.expect(requestTo("http://localhost:8000/api/ml/forecast"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withException(new IOException("Connection refused")));

        mockMvc.perform(post("/api/datasets/" + datasetId + "/analyze"))
            .andExpect(status().isServiceUnavailable())
            .andExpect(jsonPath("$.error", is("ML Service Unavailable")))
            .andExpect(jsonPath("$.message", containsString("Python ML service is unreachable")));
    }

    private Long uploadAndProcessSampleCsv() throws Exception {
        String csvContent = """
            Date,Product_ID,Product_Name,Category,Quantity_Sold,Unit_Price,Revenue,Current_Stock,Supplier_Lead_Time
            2026-01-01,P101,Basmati Rice 5kg,Grocery,25,350.00,8750.00,120,5
            2026-01-02,P101,Basmati Rice 5kg,Grocery,28,350.00,9800.00,92,5
            """;
        MockMultipartFile file = new MockMultipartFile(
            "file", "forecast_test.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/datasets/upload").file(file))
            .andExpect(status().isCreated());
        Long datasetId = datasetRepository.findAll().get(0).getId();
        mockMvc.perform(post("/api/datasets/" + datasetId + "/process"))
            .andExpect(status().isOk());
        return datasetId;
    }
}
