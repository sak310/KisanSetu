package com.kisansetu.repository;

import com.kisansetu.entity.MandiMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface MandiMasterRepository extends JpaRepository<MandiMaster, Long> {
    Optional<MandiMaster> findByDistrictDistrictIdAndMandiNameIgnoreCase(Long districtId, String mandiName);
    List<MandiMaster> findByDistrictDistrictNameIgnoreCase(String districtName);
}

