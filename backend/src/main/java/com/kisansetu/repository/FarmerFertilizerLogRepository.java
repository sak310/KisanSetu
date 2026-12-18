package com.kisansetu.repository;

import com.kisansetu.entity.FarmerFertilizerLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerFertilizerLogRepository extends JpaRepository<FarmerFertilizerLog, Long> {
    List<FarmerFertilizerLog> findByFarmerIdOrderByApplicationDateDescCreatedAtDesc(Long farmerId);
    List<FarmerFertilizerLog> findByFarmerIdAndCurrentCropIdOrderByApplicationDateDesc(Long farmerId, Long currentCropId);
    Optional<FarmerFertilizerLog> findByIdAndFarmerId(Long id, Long farmerId);
}
