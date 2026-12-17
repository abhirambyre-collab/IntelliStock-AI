package com.intellistock.repository;

import com.intellistock.entity.DatasetProcessingHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Spring Data JPA repository for dataset processing audit history.
 */
@Repository
public interface DatasetProcessingHistoryRepository extends JpaRepository<DatasetProcessingHistory, Long> {

    List<DatasetProcessingHistory> findByDatasetIdOrderByStartedAtDesc(Long datasetId);

    Optional<DatasetProcessingHistory> findTopByDatasetIdOrderByStartedAtDesc(Long datasetId);

    void deleteByDatasetId(Long datasetId);
}
