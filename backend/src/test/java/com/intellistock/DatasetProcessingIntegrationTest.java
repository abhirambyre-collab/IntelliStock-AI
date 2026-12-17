package com.intellistock;

import com.intellistock.entity.Dataset;
import com.intellistock.entity.DatasetStatus;
import com.intellistock.entity.Product;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Integration tests for Phase 5: dataset cleaning, deduplication,
 * missing value handling, MySQL/JPA persistence, duplicate import prevention,
 * and processing REST APIs.
 */
@SpringBootTest
@AutoConfigureMockMvc
class DatasetProcessingIntegrationTest {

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
    void shouldCleanProcessPersistAndPreventDuplicateImport() throws Exception {
        // Includes: inconsistent spacing/casing, missing Revenue, missing Category,
        // missing Supplier_Lead_Time, zero revenue recompute, duplicate row, and invalid rows
        String csvContent = """
            Date,Product_ID,Product_Name,Category,Quantity_Sold,Unit_Price,Revenue,Current_Stock,Supplier_Lead_Time
            2026-01-01, p101 ,  Basmati   Rice 5kg , grocery ,20,350.00,,100,5
            2026-01-01, p101 ,  Basmati   Rice 5kg , grocery ,20,350.00,,100,5
            2026-01-02,P101,Basmati Rice 5kg,GROCERY,30,355.00,0,70,5
            2026-01-02,P102,Fresh Milk 1L,,40,64.00,2560.00,25,
            2026-01-03,P103,Invalid Price Item,Dairy,5,0,0,10,2
            bad-date,P104,Bad Date Item,Dairy,5,100,500,10,2
            2026-01-03,P105,Negative Qty Item,Dairy,-3,100,300,10,2
            """;

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "cleaning_test.csv",
            "text/csv",
            csvContent.getBytes(StandardCharsets.UTF_8)
        );

        mockMvc.perform(multipart("/api/datasets/upload")
                .file(file)
                .param("datasetName", "Cleaning & Persistence Test"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.dataset.status", is("UPLOADED")));

        Long datasetId = datasetRepository.findAll().get(0).getId();

        // Check status before processing
        mockMvc.perform(get("/api/datasets/" + datasetId + "/processing-status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.datasetStatus", is("UPLOADED")))
            .andExpect(jsonPath("$.latestRunStatus", is("NOT_STARTED")));

        // Start processing
        mockMvc.perform(post("/api/datasets/" + datasetId + "/process"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.datasetStatus", is("PROCESSED")))
            .andExpect(jsonPath("$.processingStatus", is("COMPLETED")))
            .andExpect(jsonPath("$.totalRecordsProcessed", is(7)))
            .andExpect(jsonPath("$.storedSalesRecords", is(3)))
            .andExpect(jsonPath("$.productsStored", is(2)))
            .andExpect(jsonPath("$.categoriesStored", is(2)))
            .andExpect(jsonPath("$.duplicateRecords", is(1)))
            .andExpect(jsonPath("$.rejectedRecords", is(3)));

        // Verify database persistence
        assertThat(categoryRepository.countByDatasetId(datasetId)).isEqualTo(2); // Grocery & Uncategorized
        assertThat(productRepository.countByDatasetId(datasetId)).isEqualTo(2);
        assertThat(salesRecordRepository.countByDatasetId(datasetId)).isEqualTo(3);
        assertThat(historyRepository.findByDatasetIdOrderByStartedAtDesc(datasetId)).hasSize(1);

        // Verify P101 kept cleaned name, normalized category, and latest stock (70 on 2026-01-02)
        Product p101 = productRepository.findByDatasetIdAndProductCode(datasetId, "P101").orElseThrow();
        assertThat(p101.getProductName()).isEqualTo("Basmati Rice 5kg");
        assertThat(p101.getCategory()).isEqualTo("Grocery");
        assertThat(p101.getCurrentStock()).isEqualTo(70);

        // Verify P102 defaulted category and lead time
        Product p102 = productRepository.findByDatasetIdAndProductCode(datasetId, "P102").orElseThrow();
        assertThat(p102.getCategory()).isEqualTo("Uncategorized");
        assertThat(p102.getSupplierLeadTime()).isEqualTo(3);

        // Verify duplicate re-processing is blocked with 409 Conflict
        mockMvc.perform(post("/api/datasets/" + datasetId + "/process"))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.error", is("Duplicate Import")));

        assertThat(salesRecordRepository.countByDatasetId(datasetId)).isEqualTo(3);

        // Verify read APIs: status, summary, products, paginated sales, history
        mockMvc.perform(get("/api/datasets/" + datasetId + "/processing-status"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.datasetStatus", is("PROCESSED")))
            .andExpect(jsonPath("$.latestRunStatus", is("COMPLETED")));

        mockMvc.perform(get("/api/datasets/" + datasetId + "/processing-summary"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.storedSalesRecords", is(3)));

        mockMvc.perform(get("/api/datasets/" + datasetId + "/products"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(2)));

        mockMvc.perform(get("/api/datasets/" + datasetId + "/sales").param("page", "0").param("size", "2"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.records", hasSize(2)))
            .andExpect(jsonPath("$.totalElements", is(3)))
            .andExpect(jsonPath("$.totalPages", is(2)));

        mockMvc.perform(get("/api/datasets/" + datasetId + "/processing-history"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$", hasSize(1)))
            .andExpect(jsonPath("$[0].status", is("COMPLETED")));

        // Verify deleting a processed dataset cleans up all child tables cleanly
        mockMvc.perform(delete("/api/datasets/" + datasetId))
            .andExpect(status().isOk());

        assertThat(datasetRepository.count()).isZero();
        assertThat(salesRecordRepository.count()).isZero();
        assertThat(productRepository.count()).isZero();
        assertThat(categoryRepository.count()).isZero();
    }

    @Test
    void shouldHandleNotFoundAndMissingStoredFileDuringProcessing() throws Exception {
        mockMvc.perform(post("/api/datasets/99999/process"))
            .andExpect(status().isNotFound());

        Dataset orphan = new Dataset();
        orphan.setDatasetName("Missing File Dataset");
        orphan.setOriginalFilename("missing.csv");
        orphan.setStoredFilename("nonexistent_file.csv");
        orphan.setFileType("CSV");
        orphan.setStatus(DatasetStatus.UPLOADED);
        orphan = datasetRepository.save(orphan);

        mockMvc.perform(post("/api/datasets/" + orphan.getId() + "/process"))
            .andExpect(status().isNotFound());

        Dataset updated = datasetRepository.findById(orphan.getId()).orElseThrow();
        assertThat(updated.getStatus()).isEqualTo(DatasetStatus.FAILED);
        assertThat(historyRepository.findByDatasetIdOrderByStartedAtDesc(orphan.getId()))
            .hasSize(1)
            .allMatch(h -> "FAILED".equals(h.getStatus()));
    }
}
