package com.kisansetu.repository;

import com.kisansetu.entity.CropLossApplication;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CropLossApplicationRepository extends JpaRepository<CropLossApplication, Long> {
    List<CropLossApplication> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    Optional<CropLossApplication> findByIdAndFarmerId(Long id, Long farmerId);
    Optional<CropLossApplication> findByReferenceNo(String referenceNo);

    @Query("SELECT DISTINCT a FROM CropLossApplication a JOIN FETCH a.farmer f JOIN FETCH f.user ORDER BY a.createdAt DESC, a.id DESC")
    List<CropLossApplication> findAllWithFarmerOrderByCreatedAtDesc();
}
