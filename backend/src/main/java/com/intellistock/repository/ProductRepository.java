package com.intellistock.repository;

import com.intellistock.entity.Product;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for products belonging to an uploaded dataset.
 */
@Repository
public interface ProductRepository extends JpaRepository<Product, Long> {

    List<Product> findByDatasetIdOrderByProductNameAsc(Long datasetId);

    Optional<Product> findByDatasetIdAndProductCode(Long datasetId, String productCode);

    long countByDatasetId(Long datasetId);

    void deleteByDatasetId(Long datasetId);
}
