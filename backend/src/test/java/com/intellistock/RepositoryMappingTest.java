package com.intellistock;

import com.intellistock.entity.Dataset;
import com.intellistock.entity.DatasetStatus;
import com.intellistock.entity.Product;
import com.intellistock.entity.SalesRecord;
import com.intellistock.repository.DatasetRepository;
import com.intellistock.repository.ProductRepository;
import com.intellistock.repository.SalesRecordRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Verifies that JPA entities and Spring Data repositories load and persist cleanly.
 */
@DataJpaTest
class RepositoryMappingTest {

    @Autowired
    private DatasetRepository datasetRepository;

    @Autowired
    private ProductRepository productRepository;

    @Autowired
    private SalesRecordRepository salesRecordRepository;

    @Test
    void shouldPersistDatasetProductAndSalesRecord() {
        Dataset dataset = new Dataset();
        dataset.setDatasetName("Test Retail Dataset");
        dataset.setOriginalFilename("test.csv");
        dataset.setFileType("CSV");
        dataset.setStatus(DatasetStatus.UPLOADED);
        dataset = datasetRepository.save(dataset);

        Product product = new Product();
        product.setDataset(dataset);
        product.setProductCode("P101");
        product.setProductName("Basmati Rice 5kg");
        product.setCategory("Grocery");
        product.setUnitPrice(new BigDecimal("350.00"));
        product.setCurrentStock(45);
        product.setSupplierLeadTime(5);
        product = productRepository.save(product);

        SalesRecord record = new SalesRecord();
        record.setDataset(dataset);
        record.setProduct(product);
        record.setSaleDate(LocalDate.of(2026, 1, 1));
        record.setQuantitySold(25);
        record.setUnitPrice(new BigDecimal("350.00"));
        record.setRevenue(new BigDecimal("8750.00"));
        record.setStockSnapshot(45);
        salesRecordRepository.save(record);

        assertThat(datasetRepository.findAll()).hasSize(1);
        assertThat(productRepository.countByDatasetId(dataset.getId())).isEqualTo(1L);
        assertThat(salesRecordRepository.findByDatasetIdOrderBySaleDateAsc(dataset.getId())).hasSize(1);
    }
}
