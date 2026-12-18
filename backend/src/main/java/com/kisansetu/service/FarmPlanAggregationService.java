package com.kisansetu.service;

import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.repository.FarmRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

/**
 * Privacy-preserving aggregation of explicitly confirmed farmer cultivation plans
 * grouped by standardized crop and Maharashtra district.
 * Never counts unconfirmed preferred crops or saved recommendations, and never exposes
 * individual farmer identities.
 */
@Service
public class FarmPlanAggregationService {

    @Autowired
    private FarmRepository farmRepository;

    public static class ConfirmedPlanAggregate {
        private final String crop;
        private final String district;
        private final String harvestPeriod;
        private final int confirmedFarmCount;
        private final double totalConfirmedAcres;
        private final double irrigatedSharePct;

        public ConfirmedPlanAggregate(String crop, String district, String harvestPeriod,
                                      int confirmedFarmCount, double totalConfirmedAcres, double irrigatedSharePct) {
            this.crop = crop;
            this.district = district;
            this.harvestPeriod = harvestPeriod;
            this.confirmedFarmCount = confirmedFarmCount;
            this.totalConfirmedAcres = totalConfirmedAcres;
            this.irrigatedSharePct = irrigatedSharePct;
        }

        public String getCrop() { return crop; }
        public String getDistrict() { return district; }
        public String getHarvestPeriod() { return harvestPeriod; }
        public int getConfirmedFarmCount() { return confirmedFarmCount; }
        public double getTotalConfirmedAcres() { return totalConfirmedAcres; }
        public double getIrrigatedSharePct() { return irrigatedSharePct; }
    }

    @Transactional(readOnly = true)
    public ConfirmedPlanAggregate getConfirmedDistrictCropPlan(String crop, String district, String harvestPeriod) {
        if (crop == null || crop.trim().isEmpty()) {
            return new ConfirmedPlanAggregate("", district, harvestPeriod, 0, 0.0, 0.0);
        }
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(crop.trim());
        String cleanDistrict = MarketRecordIngestionService.normalizeDistrict(district);
        String cleanPeriod = harvestPeriod != null ? harvestPeriod.trim().toLowerCase() : "";

        int count = 0;
        double totalAcres = 0.0;
        double irrigatedAcres = 0.0;

        List<Farm> farms = farmRepository.findByCropPlanConfirmedTrue();
        for (Farm farm : farms) {
            if (!Boolean.TRUE.equals(farm.getCropPlanConfirmed())) {
                continue;
            }
            Farmer farmer = farm.getFarmer();
            // Never mix DEMO/TEST farmer records into genuine regional supply calculations
            if (Boolean.TRUE.equals(farm.getIsDemo()) || (farmer != null && Boolean.TRUE.equals(farmer.getIsDemo()))) {
                continue;
            }
            if (farm.getCurrentCrops() == null || farm.getCurrentCrops().trim().isEmpty()) {
                continue;
            }
            double cultAcres = farm.getCultivatedAreaInAcres();
            if (cultAcres <= 0) {
                continue;
            }
            if (farmer == null || farmer.getDistrict() == null) {
                continue;
            }
            String fDistrict = MarketRecordIngestionService.normalizeDistrict(farmer.getDistrict());
            if (cleanDistrict != null && !cleanDistrict.isEmpty() && !fDistrict.equalsIgnoreCase(cleanDistrict)) {
                continue;
            }
            if (!cleanPeriod.isEmpty() && farm.getExpectedHarvestPeriod() != null
                    && !farm.getExpectedHarvestPeriod().trim().isEmpty()
                    && !farm.getExpectedHarvestPeriod().trim().toLowerCase().contains(cleanPeriod)
                    && !cleanPeriod.contains(farm.getExpectedHarvestPeriod().trim().toLowerCase())) {
                // Keep district+crop matching when harvest period text differs only slightly, unless mutually exclusive seasons
                String fp = farm.getExpectedHarvestPeriod().trim().toLowerCase();
                if ((cleanPeriod.contains("kharif") && fp.contains("rabi")) || (cleanPeriod.contains("rabi") && fp.contains("kharif"))) {
                    continue;
                }
            }

            List<String> plannedCrops = parseCropList(farm.getCurrentCrops());
            boolean matchesCrop = false;
            for (String pc : plannedCrops) {
                if (CropTaxonomyCatalog.standardizeCropName(pc).equalsIgnoreCase(stdCrop)) {
                    matchesCrop = true;
                    break;
                }
            }
            if (!matchesCrop) {
                continue;
            }

            double shareAcres = cultAcres / Math.max(1, plannedCrops.size());
            count++;
            totalAcres += shareAcres;
            double irr = farm.getIrrigatedAreaInAcres();
            if (irr > 0) {
                irrigatedAcres += Math.min(shareAcres, irr / Math.max(1, plannedCrops.size()));
            }
        }

        double roundedAcres = Math.round(totalAcres * 100.0) / 100.0;
        double irrPct = totalAcres > 0 ? Math.round((irrigatedAcres / totalAcres) * 1000.0) / 10.0 : 0.0;
        return new ConfirmedPlanAggregate(stdCrop, cleanDistrict != null ? cleanDistrict : "Maharashtra",
                harvestPeriod != null ? harvestPeriod : "", count, roundedAcres, irrPct);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDistrictSummaryMetrics(String district) {
        String cleanDistrict = MarketRecordIngestionService.normalizeDistrict(district);
        int confirmedFarms = 0;
        double totalConfirmedAcres = 0.0;
        Map<String, Double> cropAcres = new LinkedHashMap<>();

        for (Farm farm : farmRepository.findByCropPlanConfirmedTrue()) {
            Farmer farmer = farm.getFarmer();
            // Exclude DEMO/TEST farms from real confirmed farmer acreage metrics
            if (Boolean.TRUE.equals(farm.getIsDemo()) || (farmer != null && Boolean.TRUE.equals(farmer.getIsDemo()))) {
                continue;
            }
            if (!Boolean.TRUE.equals(farm.getCropPlanConfirmed()) || farm.getCurrentCrops() == null) {
                continue;
            }
            double cultAcres = farm.getCultivatedAreaInAcres();
            if (cultAcres <= 0) {
                continue;
            }
            if (farmer == null || farmer.getDistrict() == null) {
                continue;
            }
            if (cleanDistrict != null && !cleanDistrict.isEmpty()
                    && !MarketRecordIngestionService.normalizeDistrict(farmer.getDistrict()).equalsIgnoreCase(cleanDistrict)) {
                continue;
            }
            List<String> plannedCrops = parseCropList(farm.getCurrentCrops());
            if (plannedCrops.isEmpty()) continue;

            confirmedFarms++;
            totalConfirmedAcres += cultAcres;
            double share = cultAcres / plannedCrops.size();
            for (String pc : plannedCrops) {
                String std = CropTaxonomyCatalog.standardizeCropName(pc);
                cropAcres.put(std, Math.round((cropAcres.getOrDefault(std, 0.0) + share) * 100.0) / 100.0);
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("district", cleanDistrict != null ? cleanDistrict : "All Maharashtra");
        out.put("confirmedFarmCount", confirmedFarms);
        out.put("totalConfirmedAcres", Math.round(totalConfirmedAcres * 100.0) / 100.0);
        out.put("cropConfirmedAcres", cropAcres);
        return out;
    }

    private List<String> parseCropList(String raw) {
        List<String> result = new ArrayList<>();
        if (raw == null) return result;
        for (String token : raw.split("[,;/|]+")) {
            String t = token.trim();
            if (!t.isEmpty()) result.add(t);
        }
        return result;
    }
}
