package com.kisansetu.repository;

import com.kisansetu.entity.HistoricalMarketPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface HistoricalMarketPriceRepository extends JpaRepository<HistoricalMarketPrice, Long> {

    @Query("SELECT h FROM HistoricalMarketPrice h JOIN FETCH h.mandi m JOIN FETCH m.district d " +
           "WHERE LOWER(h.crop.standardizedName) = LOWER(:cropName) ORDER BY h.arrivalDate DESC")
    List<HistoricalMarketPrice> findAllByCropNameDesc(@Param("cropName") String cropName);

    @Query("SELECT h.dataYear, COUNT(h), MIN(h.arrivalDate), MAX(h.arrivalDate) " +
           "FROM HistoricalMarketPrice h GROUP BY h.dataYear ORDER BY h.dataYear ASC")
    List<Object[]> summarizeByYear();

    @Query("SELECT COUNT(DISTINCT h.crop.cropId) FROM HistoricalMarketPrice h")
    long countDistinctCrops();

    @Query("SELECT h.crop.standardizedName, h.dataYear, COUNT(h), MIN(h.arrivalDate), MAX(h.arrivalDate) " +
           "FROM HistoricalMarketPrice h GROUP BY h.crop.standardizedName, h.dataYear " +
           "ORDER BY h.crop.standardizedName ASC, h.dataYear ASC")
    List<Object[]> summarizeCoverageByCropAndYear();

    @Query("SELECT MIN(h.arrivalDate), MAX(h.arrivalDate) FROM HistoricalMarketPrice h")
    Object[] findDateRange();
}

