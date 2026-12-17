package com.intellistock.repository;

import com.intellistock.entity.RestockRecommendation;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for smart restocking recommendations.
 */
@Repository
public interface RestockRecommendationRepository extends JpaRepository<RestockRecommendation, Long> {

    @EntityGraph(attributePaths = {"product"})
    List<RestockRecommendation> findByDatasetIdOrderByRecommendedOrderQtyDesc(Long datasetId);

    void deleteByDatasetId(Long datasetId);
}
