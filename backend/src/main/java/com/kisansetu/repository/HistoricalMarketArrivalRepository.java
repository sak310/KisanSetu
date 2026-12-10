package com.kisansetu.repository;

import com.kisansetu.entity.HistoricalMarketArrival;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface HistoricalMarketArrivalRepository extends JpaRepository<HistoricalMarketArrival, Long> {

    @Query("SELECT a FROM HistoricalMarketArrival a JOIN FETCH a.mandi m JOIN FETCH m.district d " +
           "WHERE LOWER(a.crop.standardizedName) = LOWER(:cropName) ORDER BY a.arrivalDate DESC")
    List<HistoricalMarketArrival> findAllByCropNameDesc(@Param("cropName") String cropName);

    @Query("SELECT a.dataYear, COUNT(a) FROM HistoricalMarketArrival a GROUP BY a.dataYear ORDER BY a.dataYear ASC")
    List<Object[]> summarizeByYear();
}

