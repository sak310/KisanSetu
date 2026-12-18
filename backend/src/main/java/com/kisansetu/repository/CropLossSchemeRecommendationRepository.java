package com.kisansetu.repository;

import com.kisansetu.entity.CropLossSchemeRecommendation;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CropLossSchemeRecommendationRepository extends JpaRepository<CropLossSchemeRecommendation, Long> {
    List<CropLossSchemeRecommendation> findByApplicationIdOrderByCreatedAtDescIdDesc(Long applicationId);
}
