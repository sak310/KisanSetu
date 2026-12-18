package com.kisansetu.controller;

import com.kisansetu.entity.DistrictMaster;
import com.kisansetu.repository.DistrictMasterRepository;
import com.kisansetu.service.MaharashtraGeoCatalog;
import com.kisansetu.service.MarketRecordIngestionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@RestController
@RequestMapping("/api/v1/locations")
public class LocationController {

    @Autowired
    private DistrictMasterRepository districtMasterRepository;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    /**
     * Dynamically loads all recognized Maharashtra districts from district_master
     * enriched with verified talukas and honest per-district database coverage counts.
     */
    @GetMapping("/districts")
    public ResponseEntity<Map<String, Object>> getMaharashtraDistricts() {
        List<DistrictMaster> dbRows = districtMasterRepository
                .findByStateNameIgnoreCaseOrderByDistrictNameAsc("Maharashtra");

        Map<Long, Integer> mandiCounts = new HashMap<>();
        Map<Long, Long> priceCounts = new HashMap<>();
        Map<Long, Long> prodCounts = new HashMap<>();

        if (jdbcTemplate != null) {
            jdbcTemplate.query(
                    "SELECT m.district_id, COUNT(DISTINCT m.mandi_id) AS mc FROM mandi_master m GROUP BY m.district_id",
                    rs -> { mandiCounts.put(rs.getLong("district_id"), rs.getInt("mc")); });
            jdbcTemplate.query(
                    "SELECT m.district_id, COUNT(h.record_id) AS pc FROM historical_market_prices h " +
                    "INNER JOIN mandi_master m ON h.mandi_id = m.mandi_id GROUP BY m.district_id",
                    rs -> { priceCounts.put(rs.getLong("district_id"), rs.getLong("pc")); });
            jdbcTemplate.query(
                    "SELECT p.district_id, COUNT(p.production_id) AS prc FROM historical_crop_production p GROUP BY p.district_id",
                    rs -> { prodCounts.put(rs.getLong("district_id"), rs.getLong("prc")); });
        }

        // Group DB rows by canonical district name so UI never sees spelling duplicates even before cleanup
        Map<String, Map<String, Object>> mergedByCanonical = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);

        for (DistrictMaster dm : dbRows) {
            String canonical = MarketRecordIngestionService.normalizeDistrict(dm.getDistrictName());
            MaharashtraGeoCatalog.DistrictInfo info = MaharashtraGeoCatalog.findDistrict(canonical);
            if (info == null) continue;

            long dId = dm.getDistrictId();
            int mCnt = mandiCounts.getOrDefault(dId, 0);
            long pCnt = priceCounts.getOrDefault(dId, 0L);
            long prCnt = prodCounts.getOrDefault(dId, 0L);

            Map<String, Object> existing = mergedByCanonical.get(info.canonicalName);
            if (existing == null) {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("districtId", dId);
                row.put("districtName", info.canonicalName);
                row.put("displayName", info.displayName);
                row.put("stateName", "Maharashtra");
                row.put("districtCode", dm.getDistrictCode() != null ? dm.getDistrictCode() : info.code);
                row.put("lat", info.lat);
                row.put("lon", info.lon);
                row.put("annualRainfallBaselineMm", info.annualRainfallMm);
                row.put("talukas", info.talukas);
                row.put("mandiCount", mCnt);
                row.put("marketPriceCount", pCnt);
                row.put("productionRecordCount", prCnt);
                row.put("hasMarketData", pCnt > 0);
                row.put("hasProductionData", prCnt > 0);
                row.put("hasWeatherCoords", true);
                mergedByCanonical.put(info.canonicalName, row);
            } else {
                int newM = ((Number) existing.get("mandiCount")).intValue() + mCnt;
                long newP = ((Number) existing.get("marketPriceCount")).longValue() + pCnt;
                long newPr = ((Number) existing.get("productionRecordCount")).longValue() + prCnt;
                existing.put("mandiCount", newM);
                existing.put("marketPriceCount", newP);
                existing.put("productionRecordCount", newPr);
                existing.put("hasMarketData", newP > 0);
                existing.put("hasProductionData", newPr > 0);
            }
        }

        // Ensure every recognized Maharashtra district from catalog is present
        for (MaharashtraGeoCatalog.DistrictInfo info : MaharashtraGeoCatalog.getAllDistricts()) {
            mergedByCanonical.computeIfAbsent(info.canonicalName, k -> {
                Map<String, Object> row = new LinkedHashMap<>();
                row.put("districtId", null);
                row.put("districtName", info.canonicalName);
                row.put("displayName", info.displayName);
                row.put("stateName", "Maharashtra");
                row.put("districtCode", info.code);
                row.put("lat", info.lat);
                row.put("lon", info.lon);
                row.put("annualRainfallBaselineMm", info.annualRainfallMm);
                row.put("talukas", info.talukas);
                row.put("mandiCount", 0);
                row.put("marketPriceCount", 0L);
                row.put("productionRecordCount", 0L);
                row.put("hasMarketData", false);
                row.put("hasProductionData", false);
                row.put("hasWeatherCoords", true);
                return row;
            });
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("state", "Maharashtra");
        out.put("totalDistricts", mergedByCanonical.size());
        out.put("districts", new ArrayList<>(mergedByCanonical.values()));
        return ResponseEntity.ok(out);
    }

    @GetMapping("/districts/{district}/coverage")
    public ResponseEntity<Map<String, Object>> getDistrictCoverage(@PathVariable String district) {
        String canonical = MarketRecordIngestionService.normalizeDistrict(district);
        MaharashtraGeoCatalog.DistrictInfo info = MaharashtraGeoCatalog.findDistrict(canonical);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("districtName", info != null ? info.canonicalName : canonical);
        out.put("displayName", info != null ? info.displayName : canonical);
        out.put("verifiedDistrict", info != null);
        out.put("talukas", info != null ? info.talukas : Collections.emptyList());

        if (jdbcTemplate != null) {
            List<Map<String, Object>> mandis = jdbcTemplate.queryForList(
                    "SELECT m.mandi_name, COUNT(h.record_id) AS records, MAX(h.arrival_date) AS latest_date " +
                    "FROM mandi_master m " +
                    "INNER JOIN district_master d ON m.district_id = d.district_id " +
                    "LEFT JOIN historical_market_prices h ON h.mandi_id = m.mandi_id " +
                    "WHERE LOWER(d.district_name) = LOWER(?) " +
                    "GROUP BY m.mandi_name ORDER BY COUNT(h.record_id) DESC",
                    canonical);
            long prodCount = jdbcTemplate.queryForObject(
                    "SELECT COUNT(*) FROM historical_crop_production p INNER JOIN district_master d ON p.district_id = d.district_id " +
                    "WHERE LOWER(d.district_name) = LOWER(?)",
                    Long.class, canonical);
            out.put("mandiCount", mandis.size());
            out.put("mandis", mandis);
            out.put("productionRecordCount", prodCount);
            out.put("hasMarketData", mandis.stream().anyMatch(m -> ((Number) m.get("records")).longValue() > 0));
            out.put("hasProductionData", prodCount > 0);
        } else {
            out.put("mandiCount", 0);
            out.put("mandis", Collections.emptyList());
            out.put("productionRecordCount", 0L);
            out.put("hasMarketData", false);
            out.put("hasProductionData", false);
        }
        return ResponseEntity.ok(out);
    }
}
