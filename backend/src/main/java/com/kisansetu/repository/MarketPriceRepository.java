package com.kisansetu.repository;

import com.kisansetu.entity.MarketPrice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDate;
import java.util.List;

@Repository
public interface MarketPriceRepository extends JpaRepository<MarketPrice, Long> {
    List<MarketPrice> findByCropIdOrderByPriceDateDesc(Long cropId);
    List<MarketPrice> findByCropIdAndMarketIdOrderByPriceDateDesc(Long cropId, Long marketId);

    @Query("SELECT mp FROM MarketPrice mp WHERE mp.priceDate = :priceDate")
    List<MarketPrice> findCurrentPrices(@Param("priceDate") LocalDate priceDate);

    @Query("SELECT mp FROM MarketPrice mp ORDER BY mp.priceDate DESC")
    List<MarketPrice> findRecentPrices();

    boolean existsByCropIdAndMarketIdAndPriceDateAndVarietyIgnoreCase(
            Long cropId, Long marketId, LocalDate priceDate, String variety);

    @Query("SELECT mp FROM MarketPrice mp WHERE mp.crop.id = :cropId AND mp.priceDate >= :fromDate ORDER BY mp.priceDate ASC")
    List<MarketPrice> findByCropIdFromDate(@Param("cropId") Long cropId, @Param("fromDate") LocalDate fromDate);

    @Query("SELECT COUNT(DISTINCT mp.crop.id) FROM MarketPrice mp")
    long countDistinctCrops();

    @Query("SELECT mp.crop.id, mp.market.id, mp.priceDate, COALESCE(mp.variety, 'Other') " +
           "FROM MarketPrice mp WHERE mp.priceDate BETWEEN :fromDate AND :toDate")
    List<Object[]> findDedupTuplesBetween(@Param("fromDate") LocalDate fromDate, @Param("toDate") LocalDate toDate);
}

