package com.intellistock;

import com.intellistock.repository.*;
import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** End-to-end coverage for processed dataset summaries and report downloads. */
@SpringBootTest
@AutoConfigureMockMvc
class ReportIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private DatasetRepository datasetRepository;
    @Autowired private DatasetProcessingHistoryRepository historyRepository;
    @Autowired private AnomalyRecordRepository anomalyRepository;
    @Autowired private RestockRecommendationRepository restockRepository;
    @Autowired private ForecastResultRepository forecastRepository;
    @Autowired private SalesRecordRepository salesRepository;
    @Autowired private ProductRepository productRepository;
    @Autowired private CategoryRepository categoryRepository;

    @BeforeEach
    void cleanDb() {
        anomalyRepository.deleteAll();
        restockRepository.deleteAll();
        forecastRepository.deleteAll();
        historyRepository.deleteAll();
        salesRepository.deleteAll();
        productRepository.deleteAll();
        categoryRepository.deleteAll();
        datasetRepository.deleteAll();
    }

    @Test
    void shouldSummarizeProcessedDatasetAndExportCsvAndExcel() throws Exception {
        String csv = "Date,Product_ID,Product_Name,Category,Quantity_Sold,Unit_Price,Revenue,Current_Stock,Supplier_Lead_Time\n"
            + "2026-02-01,P701,Tea 500g,Grocery,5,10,50,20,3\n"
            + "2026-02-02,P701,Tea 500g,Grocery,7,10,70,15,3\n";
        MockMultipartFile file = new MockMultipartFile("file", "report_test.csv", "text/csv", csv.getBytes(StandardCharsets.UTF_8));

        String upload = mockMvc.perform(multipart("/api/datasets/upload").file(file).param("datasetName", "Report E2E"))
            .andExpect(status().isCreated())
            .andReturn().getResponse().getContentAsString();
        long datasetId = com.fasterxml.jackson.databind.json.JsonMapper.builder().build()
            .readTree(upload).path("dataset").path("id").asLong();

        mockMvc.perform(post("/api/datasets/" + datasetId + "/process"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.datasetStatus", is("PROCESSED")));

        mockMvc.perform(get("/api/reports/" + datasetId + "/summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.datasetName", is("Report E2E")))
            .andExpect(jsonPath("$.analyticsAvailable", is(true)))
            .andExpect(jsonPath("$.totalRevenue", is(120.0)))
            .andExpect(jsonPath("$.totalQuantitySold", is(12)))
            .andExpect(jsonPath("$.totalProducts", is(1)))
            .andExpect(jsonPath("$.categoryBreakdown[0].category", is("Grocery")))
            .andExpect(jsonPath("$.bestSellingProducts[0].productCode", is("P701")));

        byte[] csvReport = mockMvc.perform(get("/api/reports/" + datasetId + "/export")
                .param("type", "summary").param("format", "csv"))
            .andExpect(status().isOk())
            .andExpect(content().contentTypeCompatibleWith("text/csv"))
            .andExpect(header().string("Content-Disposition", containsString("Report_E2E_summary_report.csv")))
            .andReturn().getResponse().getContentAsByteArray();
        String csvText = new String(csvReport, StandardCharsets.UTF_8);
        assertTrue(csvText.contains("Total Revenue (INR)"));
        assertTrue(csvText.contains("120.00"));

        byte[] excelReport = mockMvc.perform(get("/api/reports/" + datasetId + "/export")
                .param("type", "full").param("format", "xlsx"))
            .andExpect(status().isOk())
            .andExpect(content().contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")))
            .andExpect(header().string("Content-Disposition", containsString("Report_E2E_full_report.xlsx")))
            .andReturn().getResponse().getContentAsByteArray();
        try (var workbook = WorkbookFactory.create(new ByteArrayInputStream(excelReport))) {
            assertTrue(workbook.getNumberOfSheets() >= 1);
            assertTrue(workbook.getSheet("Executive Summary") != null);
        }
    }
}
