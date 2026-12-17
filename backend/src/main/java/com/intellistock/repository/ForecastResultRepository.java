package com.intellistock.repository;

import com.intellistock.entity.ForecastResult;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for ML demand forecast results.
 */
@Repository
public interface ForecastResultRepository extends JpaRepository<ForecastResult, Long> {

    @EntityGraph(attributePaths = {"product"})
    List<ForecastResult> findByDatasetIdOrderByProductProductNameAscHorizonDaysAsc(Long datasetId);

    void deleteByDatasetId(Long datasetId);
}
