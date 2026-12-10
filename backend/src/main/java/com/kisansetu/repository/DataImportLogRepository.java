package com.kisansetu.repository;

import com.kisansetu.entity.DataImportLog;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface DataImportLogRepository extends JpaRepository<DataImportLog, Long> {
    List<DataImportLog> findTop50ByOrderByImportedAtDesc();
    List<DataImportLog> findByImportStatusOrderByImportedAtDesc(String importStatus);
}

