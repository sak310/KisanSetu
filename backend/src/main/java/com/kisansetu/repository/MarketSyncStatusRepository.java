package com.kisansetu.repository;

import com.kisansetu.entity.MarketSyncStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface MarketSyncStatusRepository extends JpaRepository<MarketSyncStatus, Long> {
    Optional<MarketSyncStatus> findTopByOrderByLastSyncAttemptAtDesc();
    Optional<MarketSyncStatus> findTopBySourceNameOrderByLastSyncAttemptAtDesc(String sourceName);
    Optional<MarketSyncStatus> findTopByLastSuccessfulSyncAtIsNotNullOrderByLastSuccessfulSyncAtDesc();
    java.util.List<MarketSyncStatus> findTop20ByOrderByLastSyncAttemptAtDesc();
}

