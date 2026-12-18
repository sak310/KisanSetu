package com.kisansetu.repository;

import com.kisansetu.entity.HistoricalCropProduction;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HistoricalCropProductionRepository extends JpaRepository<HistoricalCropProduction, Long> {

    @Query("SELECT p FROM HistoricalCropProduction p WHERE LOWER(p.district.districtName) = LOWER(:districtName) " +
           "ORDER BY p.yearStart DESC, p.crop.standardizedName ASC")
    List<HistoricalCropProduction> findByDistrictNameOrderByYearDesc(@Param("districtName") String districtName);

    @Query("SELECT p FROM HistoricalCropProduction p WHERE LOWER(p.district.districtName) = LOWER(:districtName) " +
           "AND LOWER(p.crop.standardizedName) = LOWER(:cropName) ORDER BY p.yearStart DESC")
    List<HistoricalCropProduction> findByDistrictAndCropOrderByYearDesc(
            @Param("districtName") String districtName,
            @Param("cropName") String cropName);

    @Query("SELECT p.agriculturalYear, COUNT(p) FROM HistoricalCropProduction p GROUP BY p.agriculturalYear ORDER BY p.agriculturalYear DESC")
    List<Object[]> summarizeByAgriculturalYear();

    @Query("SELECT DISTINCT p.agriculturalYear FROM HistoricalCropProduction p ORDER BY p.agriculturalYear DESC")
    List<String> findDistinctYears();

    /**
     * Single-query aggregate DES yield benchmarks grouped by (district, season) for a crop,
     * returning [districtName, season, AVG(yieldPerHectare), COUNT(p), MIN(yearStart), MAX(yearStart)].
     */
    @Query("SELECT p.district.districtName, p.season, AVG(p.yieldPerHectare), COUNT(p), MIN(p.yearStart), MAX(p.yearStart) " +
           "FROM HistoricalCropProduction p " +
           "WHERE LOWER(p.crop.standardizedName) = LOWER(:cropName) " +
           "AND p.yieldPerHectare IS NOT NULL AND p.yieldPerHectare > 0 " +
           "GROUP BY p.district.districtName, p.season")
    List<Object[]> summarizeYieldByDistrictAndSeason(@Param("cropName") String cropName);
}

