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
import org.springframework.web.client.RestTemplate;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Phase 11 anomaly detection persistence and filtering APIs.
 */
@SpringBootTest
@AutoConfigureMockMvc
class AnomalyIntegrationTest {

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
        historyRepository.deleteAll();
        salesRecordRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        datasetRepository.deleteAll();
    }

    @Test
    void shouldDetectPersistAndFilterAnomalies() throws Exception {
        String csvContent = """
            Date,Product_ID,Product_Name,Category,Quantity_Sold,Unit_Price,Revenue,Current_Stock,Supplier_Lead_Time
            2026-01-01,P101,Basmati Rice 5kg,Grocery,25,350.00,8750.00,45,5
            2026-01-26,P101,Basmati Rice 5kg,Grocery,88,350.00,30800.00,45,5
            2026-03-05,P101,Basmati Rice 5kg,Grocery,3,350.00,1050.00,45,5
            """;

        MockMultipartFile file = new MockMultipartFile(
            "file", "anomaly_test.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/datasets/upload").file(file))
            .andExpect(status().isCreated());
        Long datasetId = datasetRepository.findAll().get(0).getId();

        mockMvc.perform(post("/api/datasets/" + datasetId + "/process"))
            .andExpect(status().isOk());

        String mlAnomalyJson = """
            {
              "dataset_id": %d,
              "product_count": 1,
              "total_anomalies": 2,
              "spike_count": 1,
              "drop_count": 1,
              "anomalies": [
                {
                  "product_code": "P101",
                  "product_name": "Basmati Rice 5kg",
                  "category": "Grocery",
                  "anomaly_date": "2026-01-26",
                  "actual_quantity": 88,
                  "expected_quantity": 28.4,
                  "deviation_score": 4.82,
                  "anomaly_type": "SPIKE",
                  "detection_method": "Z-Score + IsolationForest",
                  "reason": "Sudden sales spike: 88 units sold vs ~28.4 expected (+210%% above baseline)."
                },
                {
                  "product_code": "P101",
                  "product_name": "Basmati Rice 5kg",
                  "category": "Grocery",
                  "anomaly_date": "2026-03-05",
                  "actual_quantity": 3,
                  "expected_quantity": 28.4,
                  "deviation_score": -2.45,
                  "anomaly_type": "DROP",
                  "detection_method": "Z-Score",
                  "reason": "Sudden sales drop: 3 units sold vs ~28.4 expected (-89%% below baseline)."
                }
              ]
            }
            """.formatted(datasetId);

        mockMlServer.expect(requestTo("http://localhost:8000/api/ml/anomalies"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(mlAnomalyJson, MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/anomalies/" + datasetId + "/detect"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.scanned", is(true)))
            .andExpect(jsonPath("$.totalAnomalies", is(2)))
            .andExpect(jsonPath("$.spikeCount", is(1)))
            .andExpect(jsonPath("$.dropCount", is(1)))
            .andExpect(jsonPath("$.anomalies", hasSize(2)));

        mockMlServer.verify();

        // Filter by SPIKE
        mockMvc.perform(get("/api/anomalies/" + datasetId).param("type", "SPIKE"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.anomalies", hasSize(1)))
            .andExpect(jsonPath("$.anomalies[0].anomalyType", is("SPIKE")))
            .andExpect(jsonPath("$.anomalies[0].actualQuantity", is(88)));
    }
}
