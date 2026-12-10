package com.kisansetu.repository;

import com.kisansetu.entity.CropAgronomicRequirement;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface CropAgronomicRequirementRepository extends JpaRepository<CropAgronomicRequirement, Long> {
    Optional<CropAgronomicRequirement> findByCropCropId(Long cropId);
}

