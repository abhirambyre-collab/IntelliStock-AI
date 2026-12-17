package com.intellistock;

import com.intellistock.repository.*;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Phase 6 Sales Analytics REST endpoints.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SalesAnalyticsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private DatasetRepository datasetRepository;

    @Autowired
    private CategoryRepository categoryRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SalesRecordRepository salesRecordRepository;

    @Autowired
    private DatasetProcessingHistoryRepository historyRepository;

    @BeforeEach
    @AfterEach
    void cleanDb() {
        historyRepository.deleteAll();
        salesRecordRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        datasetRepository.deleteAll();
    }

    @Test
    void shouldCalculateRealAnalyticsTrendsCategoriesAndRankings() throws Exception {
        String csvContent = """
            Date,Product_ID,Product_Name,Category,Quantity_Sold,Unit_Price,Revenue,Current_Stock,Supplier_Lead_Time
            2026-01-05,P101,Basmati Rice 5kg,Grocery,20,300.00,6000.00,50,5
            2026-01-05,P201,Fresh Milk 1L,Dairy,50,60.00,3000.00,20,1
            2026-01-12,P101,Basmati Rice 5kg,Grocery,10,300.00,3000.00,40,5
            2026-02-02,P301,Green Tea 100g,Beverages,5,200.00,1000.00,15,4
            """;

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "analytics_sample.csv",
            "text/csv",
            csvContent.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/datasets/upload").file(file))
            .andExpect(status().isCreated());

        Long datasetId = datasetRepository.findAll().get(0).getId();

        // Before processing, summary reports processed=false with zero values
        mockMvc.perform(get("/api/analytics/" + datasetId + "/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.processed", is(false)))
            .andExpect(jsonPath("$.totalQuantitySold", is(0)));

        // Process dataset into database
        mockMvc.perform(post("/api/datasets/" + datasetId + "/process"))
            .andExpect(status().isOk());

        // Total revenue = 6000 + 3000 + 3000 + 1000 = 13000
        // Total qty = 20 + 50 + 10 + 5 = 85
        // Active days = 3 (2026-01-05, 2026-01-12, 2026-02-02)
        // Avg daily revenue = 13000 / 3 = 4333.33
        mockMvc.perform(get("/api/analytics/" + datasetId + "/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.processed", is(true)))
            .andExpect(jsonPath("$.totalRevenue", is(13000.00)))
            .andExpect(jsonPath("$.totalQuantitySold", is(85)))
            .andExpect(jsonPath("$.totalProducts", is(3)))
            .andExpect(jsonPath("$.activeDays", is(3)))
            .andExpect(jsonPath("$.avgDailyRevenue", is(4333.33)))
            .andExpect(jsonPath("$.startDate", is("2026-01-05")))
            .andExpect(jsonPath("$.endDate", is("2026-02-02")));

        // Verify trends, category breakdown, best-selling & lowest-selling
        mockMvc.perform(get("/api/analytics/" + datasetId + "/sales"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.processed", is(true)))
            .andExpect(jsonPath("$.dailyTrends", hasSize(3)))
            .andExpect(jsonPath("$.weeklyTrends", hasSize(3)))
            .andExpect(jsonPath("$.monthlyTrends", hasSize(2)))
            .andExpect(jsonPath("$.monthlyTrends[0].label", is("2026-01")))
            .andExpect(jsonPath("$.monthlyTrends[0].totalRevenue", is(12000.00)))
            .andExpect(jsonPath("$.monthlyTrends[1].label", is("2026-02")))
            .andExpect(jsonPath("$.monthlyTrends[1].totalRevenue", is(1000.00)))
            .andExpect(jsonPath("$.categoryBreakdown", hasSize(3)))
            .andExpect(jsonPath("$.categoryBreakdown[0].category", is("Grocery")))
            .andExpect(jsonPath("$.categoryBreakdown[0].totalRevenue", is(9000.00)))
            .andExpect(jsonPath("$.bestSellingProducts[0].productCode", is("P201")))
            .andExpect(jsonPath("$.bestSellingProducts[0].totalQuantitySold", is(50)))
            .andExpect(jsonPath("$.lowestSellingProducts[0].productCode", is("P301")))
            .andExpect(jsonPath("$.lowestSellingProducts[0].totalQuantitySold", is(5)));
    }

    @Test
    void shouldReturnNotFoundForUnknownDataset() throws Exception {
        mockMvc.perform(get("/api/analytics/99999/summary"))
            .andExpect(status().isNotFound());
    }
}
