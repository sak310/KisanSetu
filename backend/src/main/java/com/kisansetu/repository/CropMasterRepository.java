package com.kisansetu.repository;

import com.kisansetu.entity.CropMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CropMasterRepository extends JpaRepository<CropMaster, Long> {
    Optional<CropMaster> findByStandardizedNameIgnoreCase(String standardizedName);
    List<CropMaster> findByActiveStatusTrueOrderByStandardizedNameAsc();
}

