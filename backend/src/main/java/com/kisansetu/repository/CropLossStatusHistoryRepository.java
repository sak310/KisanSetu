package com.kisansetu.repository;

import com.kisansetu.entity.CropLossStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface CropLossStatusHistoryRepository extends JpaRepository<CropLossStatusHistory, Long> {
    List<CropLossStatusHistory> findByApplicationIdOrderByCreatedAtAscIdAsc(Long applicationId);
}
