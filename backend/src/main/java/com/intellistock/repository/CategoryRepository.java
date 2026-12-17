package com.intellistock.repository;

import com.intellistock.entity.Category;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for normalized product categories per dataset.
 */
@Repository
public interface CategoryRepository extends JpaRepository<Category, Long> {

    List<Category> findByDatasetIdOrderByNameAsc(Long datasetId);

    Optional<Category> findByDatasetIdAndNameIgnoreCase(Long datasetId, String name);

    long countByDatasetId(Long datasetId);

    void deleteByDatasetId(Long datasetId);
}
