package com.kisansetu.repository;

import com.kisansetu.entity.DistrictMaster;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface DistrictMasterRepository extends JpaRepository<DistrictMaster, Long> {
    Optional<DistrictMaster> findByStateNameIgnoreCaseAndDistrictNameIgnoreCase(String stateName, String districtName);
    List<DistrictMaster> findByStateNameIgnoreCaseOrderByDistrictNameAsc(String stateName);
}

