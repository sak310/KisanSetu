package com.kisansetu.repository;

import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

@Repository
public interface FarmRepository extends JpaRepository<Farm, Long> {
    List<Farm> findByFarmer(Farmer farmer);
    Optional<Farm> findFirstByFarmerId(Long farmerId);
    List<Farm> findByFarmerIdIn(Collection<Long> farmerIds);
    List<Farm> findByCropPlanConfirmedTrue();
}
