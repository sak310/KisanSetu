package com.kisansetu.repository;

import com.kisansetu.entity.FarmerIrrigationLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerIrrigationLogRepository extends JpaRepository<FarmerIrrigationLog, Long> {
    List<FarmerIrrigationLog> findByFarmerIdOrderByIrrigationDateDescCreatedAtDesc(Long farmerId);
    List<FarmerIrrigationLog> findByFarmerIdAndCurrentCropIdOrderByIrrigationDateDesc(Long farmerId, Long currentCropId);
    Optional<FarmerIrrigationLog> findByIdAndFarmerId(Long id, Long farmerId);
}
