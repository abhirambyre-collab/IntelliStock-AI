package com.intellistock.repository;

import com.intellistock.entity.AnomalyRecord;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for detected sales anomaly alerts.
 */
@Repository
public interface AnomalyRecordRepository extends JpaRepository<AnomalyRecord, Long> {

    @EntityGraph(attributePaths = {"product"})
    List<AnomalyRecord> findByDatasetIdOrderByAnomalyDateDesc(Long datasetId);

    void deleteByDatasetId(Long datasetId);
}
