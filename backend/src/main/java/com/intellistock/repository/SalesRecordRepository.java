package com.intellistock.repository;

import com.intellistock.entity.SalesRecord;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for cleaned historical sales records.
 */
@Repository
public interface SalesRecordRepository extends JpaRepository<SalesRecord, Long> {

    List<SalesRecord> findByDatasetIdOrderBySaleDateAsc(Long datasetId);

    @Query("SELECT sr FROM SalesRecord sr JOIN FETCH sr.product WHERE sr.dataset.id = :datasetId ORDER BY sr.saleDate ASC")
    List<SalesRecord> findWithProductByDatasetIdOrderBySaleDateAsc(@Param("datasetId") Long datasetId);

    @EntityGraph(attributePaths = {"product"})
    Page<SalesRecord> findByDatasetIdOrderBySaleDateDescIdDesc(Long datasetId, Pageable pageable);

    List<SalesRecord> findByDatasetIdAndProductIdOrderBySaleDateAsc(Long datasetId, Long productId);

    long countByDatasetId(Long datasetId);

    void deleteByDatasetId(Long datasetId);
}
