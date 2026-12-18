package com.kisansetu.repository;

import com.kisansetu.entity.FarmerPreviousCrop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerPreviousCropRepository extends JpaRepository<FarmerPreviousCrop, Long> {
    List<FarmerPreviousCrop> findByFarmerIdOrderByHarvestDateDescCreatedAtDesc(Long farmerId);
    Optional<FarmerPreviousCrop> findByIdAndFarmerId(Long id, Long farmerId);

    /**
     * Aggregates actual genuine farmer-reported yields (in Quintals / Acre) for historical yield validation,
     * excluding demo records unless explicitly requested.
     */
    @Query(value = "SELECT COUNT(*) AS cnt, " +
                   "AVG(CASE WHEN UPPER(COALESCE(p.area_unit, 'ACRE')) LIKE '%HEC%' " +
                   "         THEN (p.actual_yield / NULLIF(p.cultivated_area, 0)) " +
                   "         ELSE (p.actual_yield / NULLIF(p.cultivated_area / 2.47105, 0)) END) AS avg_q_per_ha " +
                   "FROM farmer_previous_crops p " +
                   "INNER JOIN farmers f ON p.farmer_id = f.id " +
                   "WHERE LOWER(p.crop_name) = LOWER(:cropName) " +
                   "AND p.actual_yield IS NOT NULL AND p.actual_yield > 0 " +
                   "AND p.cultivated_area IS NOT NULL AND p.cultivated_area > 0 " +
                   "AND (:includeDemo = TRUE OR ((p.is_demo IS NULL OR p.is_demo = FALSE) AND (f.is_demo IS NULL OR f.is_demo = FALSE)))",
           nativeQuery = true)
    List<Object[]> summarizeGenuineHistoricalYieldKgBasis(
            @Param("cropName") String cropName,
            @Param("includeDemo") boolean includeDemo);
}
