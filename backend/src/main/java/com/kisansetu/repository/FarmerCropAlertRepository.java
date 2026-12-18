package com.kisansetu.repository;

import com.kisansetu.entity.FarmerCropAlert;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerCropAlertRepository extends JpaRepository<FarmerCropAlert, Long> {
    List<FarmerCropAlert> findByFarmerIdOrderByResolvedAscAlertDateDescIdDesc(Long farmerId);
    Optional<FarmerCropAlert> findByIdAndFarmerId(Long id, Long farmerId);
}
