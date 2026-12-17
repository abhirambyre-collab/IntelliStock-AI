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
 * Integration tests for Phase 10 restocking recommendation persistence and filtering APIs.
 */
@SpringBootTest
@AutoConfigureMockMvc
class RestockIntegrationTest {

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
    private RestockRecommendationRepository restockRepository;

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
        restockRepository.deleteAll();
        historyRepository.deleteAll();
        salesRecordRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        datasetRepository.deleteAll();
    }

    @Test
    void shouldGeneratePersistFilterRestockAndReflectInAnalyticsSummary() throws Exception {
        String csvContent = """
            Date,Product_ID,Product_Name,Category,Quantity_Sold,Unit_Price,Revenue,Current_Stock,Supplier_Lead_Time
            2026-01-01,P101,Basmati Rice 5kg,Grocery,25,350.00,8750.00,45,5
            2026-01-01,P103,Toor Dal 1kg,Grocery,10,165.00,1650.00,300,5
            """;

        MockMultipartFile file = new MockMultipartFile(
            "file", "restock_test.csv", "text/csv", csvContent.getBytes(StandardCharsets.UTF_8)
        );
        mockMvc.perform(multipart("/api/datasets/upload").file(file))
            .andExpect(status().isCreated());
        Long datasetId = datasetRepository.findAll().get(0).getId();

        mockMvc.perform(post("/api/datasets/" + datasetId + "/process"))
            .andExpect(status().isOk());

        String mlRestockJson = """
            {
              "dataset_id": %d,
              "product_count": 2,
              "items_needing_restock": 1,
              "recommendations": [
                {
                  "product_code": "P101",
                  "product_name": "Basmati Rice 5kg",
                  "category": "Grocery",
                  "current_stock": 45,
                  "predicted_demand_7d": 175.0,
                  "predicted_demand_30d": 750.0,
                  "avg_daily_demand": 25.0,
                  "supplier_lead_time": 5,
                  "expected_lead_time_demand": 125.0,
                  "safety_stock": 31.25,
                  "reorder_point": 156.25,
                  "target_stock_level": 506.25,
                  "recommended_order_qty": 462,
                  "stock_status": "Critical Stock",
                  "explanation": "Current stock (45) is below expected lead-time demand (125.0)."
                },
                {
                  "product_code": "P103",
                  "product_name": "Toor Dal 1kg",
                  "category": "Grocery",
                  "current_stock": 300,
                  "predicted_demand_7d": 70.0,
                  "predicted_demand_30d": 300.0,
                  "avg_daily_demand": 10.0,
                  "supplier_lead_time": 5,
                  "expected_lead_time_demand": 50.0,
                  "safety_stock": 12.5,
                  "reorder_point": 62.5,
                  "target_stock_level": 202.5,
                  "recommended_order_qty": 0,
                  "stock_status": "Healthy Stock",
                  "explanation": "Current stock (300) exceeds Reorder Point (62.5)."
                }
              ]
            }
            """.formatted(datasetId);

        mockMlServer.expect(requestTo("http://localhost:8000/api/ml/restock"))
            .andExpect(method(HttpMethod.POST))
            .andRespond(withSuccess(mlRestockJson, MediaType.APPLICATION_JSON));

        mockMvc.perform(post("/api/restock/" + datasetId + "/generate"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.available", is(true)))
            .andExpect(jsonPath("$.criticalCount", is(1)))
            .andExpect(jsonPath("$.healthyStockCount", is(1)))
            .andExpect(jsonPath("$.totalUnitsToOrder", is(462)))
            .andExpect(jsonPath("$.recommendations", hasSize(2)));

        mockMlServer.verify();

        // Filter by status
        mockMvc.perform(get("/api/restock/" + datasetId).param("status", "Critical Stock"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.recommendations", hasSize(1)))
            .andExpect(jsonPath("$.recommendations[0].productCode", is("P101")))
            .andExpect(jsonPath("$.recommendations[0].recommendedOrderQty", is(462)));

        // Analytics summary picks up real restock alert count
        mockMvc.perform(get("/api/analytics/" + datasetId + "/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.productsRequiringRestock", is(1)));
    }
}
