package com.kisansetu.repository;

import com.kisansetu.entity.FarmerDiseaseAnalysis;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerDiseaseAnalysisRepository extends JpaRepository<FarmerDiseaseAnalysis, Long> {
    List<FarmerDiseaseAnalysis> findByFarmerIdOrderByAnalysisDateDesc(Long farmerId);
    Optional<FarmerDiseaseAnalysis> findByIdAndFarmerId(Long id, Long farmerId);
}
