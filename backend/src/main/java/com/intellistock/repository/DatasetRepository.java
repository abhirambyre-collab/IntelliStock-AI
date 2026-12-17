package com.intellistock.repository;

import com.intellistock.entity.Dataset;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Spring Data JPA repository for managing uploaded Dataset records.
 */
@Repository
public interface DatasetRepository extends JpaRepository<Dataset, Long> {

    List<Dataset> findAllByOrderByUploadedAtDesc();
}
