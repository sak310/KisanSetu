package com.kisansetu.repository;

import com.kisansetu.entity.FarmerCurrentCrop;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface FarmerCurrentCropRepository extends JpaRepository<FarmerCurrentCrop, Long> {
    List<FarmerCurrentCrop> findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(Long farmerId);
    List<FarmerCurrentCrop> findByFarmerIdOrderByCreatedAtDesc(Long farmerId);
    Optional<FarmerCurrentCrop> findByIdAndFarmerId(Long id, Long farmerId);

    /**
     * Privacy-preserving projection returning ONLY anonymized plot scalars for community crop aggregation
     * (never hydrates User/Farmer personal PII like names, usernames, mobiles, or passwords).
     */
    @Query("SELECT f.id, c.district, f.district, c.season, c.cropStatus, c.cultivatedArea, c.areaUnit, " +
           "c.sowingDate, c.expectedHarvestDate, c.variety, c.expectedYield, c.isDemo, f.isDemo, u.isDemo " +
           "FROM FarmerCurrentCrop c JOIN c.farmer f JOIN f.user u " +
           "WHERE LOWER(c.cropName) = LOWER(:cropName) " +
           "AND c.archivedToPrevious = false " +
           "AND (u.active IS NULL OR u.active = true) " +
           "AND (:includeDemo = true OR ((c.isDemo IS NULL OR c.isDemo = false) " +
           "     AND (f.isDemo IS NULL OR f.isDemo = false) " +
           "     AND (u.isDemo IS NULL OR u.isDemo = false)))")
    List<Object[]> findAnonymizedPlotsByCropName(
            @Param("cropName") String cropName,
            @Param("includeDemo") boolean includeDemo);

    /**
     * Lightweight SQL summary across all active currently-growing crops without loading farmer entities.
     */
    @Query(value = "SELECT c.crop_name, COUNT(DISTINCT f.id) AS farmer_cnt, " +
                   "SUM(CASE WHEN UPPER(COALESCE(c.area_unit, 'ACRE')) LIKE '%HEC%' THEN COALESCE(c.cultivated_area, 0) " +
                   "         ELSE COALESCE(c.cultivated_area, 0) / 2.47105 END) AS area_ha " +
                   "FROM farmer_current_crops c " +
                   "INNER JOIN farmers f ON c.farmer_id = f.id " +
                   "INNER JOIN users u ON f.user_id = u.id " +
                   "WHERE c.archived_to_previous = FALSE " +
                   "AND (u.active IS NULL OR u.active = TRUE) " +
                   "AND UPPER(COALESCE(c.crop_status, 'PLANNED')) IN ('SOWN', 'GROWING', 'FLOWERING', 'FRUITING', 'HARVESTING') " +
                   "AND (:includeDemo = TRUE OR ((c.is_demo IS NULL OR c.is_demo = FALSE) " +
                   "     AND (f.is_demo IS NULL OR f.is_demo = FALSE) " +
                   "     AND (u.is_demo IS NULL OR u.is_demo = FALSE))) " +
                   "GROUP BY c.crop_name " +
                   "ORDER BY farmer_cnt DESC",
           nativeQuery = true)
    List<Object[]> summarizeActiveGrowingCrops(@Param("includeDemo") boolean includeDemo);
}
