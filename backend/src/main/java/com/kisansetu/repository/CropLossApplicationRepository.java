package com.kisansetu.repository;

import com.kisansetu.entity.CropLossApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CropLossApplicationRepository extends JpaRepository<CropLossApplication, Long> {
    List<CropLossApplication> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    Optional<CropLossApplication> findByReferenceNo(String referenceNo);
}

