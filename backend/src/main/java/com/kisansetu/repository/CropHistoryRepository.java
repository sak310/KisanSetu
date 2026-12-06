package com.kisansetu.repository;

import com.kisansetu.entity.CropHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CropHistoryRepository extends JpaRepository<CropHistory, Long> {
    List<CropHistory> findByFarmIdOrderByHarvestYearDesc(Long farmId);
}

