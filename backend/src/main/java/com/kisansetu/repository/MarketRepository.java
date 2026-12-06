package com.kisansetu.repository;

import com.kisansetu.entity.Market;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MarketRepository extends JpaRepository<Market, Long> {
    List<Market> findByDistrictIgnoreCase(String district);
    List<Market> findByIsActiveTrue();
    java.util.Optional<Market> findFirstByNameIgnoreCaseAndDistrictIgnoreCase(String name, String district);
}

