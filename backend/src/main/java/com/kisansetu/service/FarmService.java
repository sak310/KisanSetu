package com.kisansetu.service;

import com.kisansetu.dto.FarmDto;
import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.User;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.FarmRepository;
import com.kisansetu.repository.FarmerRepository;
import com.kisansetu.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;

@Service
public class FarmService {

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired(required = false)
    private com.kisansetu.repository.FarmerCurrentCropRepository currentCropRepository;

    @Transactional
    public FarmDto getFarmByUserId(Long userId) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));

        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId())
                .orElseGet(() -> {
                    Farm newFarm = new Farm();
                    newFarm.setFarmer(farmer);
                    return farmRepository.save(newFarm);
                });

        return mapToDto(farm, Collections.emptyList(), Collections.emptyList());
    }

    @Transactional
    public FarmDto saveOrUpdateFarm(Long userId, FarmDto dto) {
        Farmer farmer = farmerRepository.findByUserId(userId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "userId", userId));
        User user = farmer.getUser();

        // Ownership guard: ignore or reject mismatched farmId if provided
        if (dto.getFarmerId() != null && !dto.getFarmerId().equals(farmer.getId())) {
            throw new BadRequestException("Unauthorized: cannot modify another farmer's farm profile.");
        }

        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId())
                .orElseGet(() -> {
                    Farm f = new Farm();
                    f.setFarmer(farmer);
                    return f;
                });

        if (dto.getId() != null && farm.getId() != null && !dto.getId().equals(farm.getId())) {
            throw new BadRequestException("Unauthorized: farm record does not belong to authenticated farmer.");
        }

        validateFarmInput(dto, farm);

        List<String> changed = new ArrayList<>();
        Set<String> affected = new LinkedHashSet<>();

        // A. Farmer Information (only validated editable fields; username/role protected)
        if (dto.getFarmerName() != null && !dto.getFarmerName().trim().isEmpty()
                && !Objects.equals(dto.getFarmerName().trim(), user.getFullName())) {
            user.setFullName(dto.getFarmerName().trim());
            changed.add("farmerName");
        }
        if (dto.getMobile() != null && !dto.getMobile().trim().isEmpty()) {
            String cleanMob = dto.getMobile().trim();
            if (!Objects.equals(cleanMob, user.getMobile())) {
                if (userRepository.existsByMobileAndIdNot(cleanMob, user.getId())) {
                    throw new BadRequestException("Mobile number '" + cleanMob + "' is already registered to another account.");
                }
                user.setMobile(cleanMob);
                changed.add("mobile");
            }
        }
        if (dto.getState() != null && !dto.getState().trim().isEmpty()
                && !Objects.equals(dto.getState().trim(), farmer.getState())) {
            farmer.setState(dto.getState().trim());
            changed.add("state");
            affected.add("MANDI_SELECTION");
        }
        if (dto.getDistrict() != null && !dto.getDistrict().trim().isEmpty()
                && !Objects.equals(dto.getDistrict().trim(), farmer.getDistrict())) {
            farmer.setDistrict(dto.getDistrict().trim());
            changed.add("district");
            affected.add("WEATHER");
            affected.add("MARKET_PREDICTION");
            affected.add("CROP_RECOMMENDATION");
        }
        if (dto.getTaluka() != null && !dto.getTaluka().trim().isEmpty()
                && !Objects.equals(dto.getTaluka().trim(), farmer.getTaluka())) {
            farmer.setTaluka(dto.getTaluka().trim());
            changed.add("taluka");
            affected.add("WEATHER");
        }
        if (dto.getVillage() != null && !dto.getVillage().trim().isEmpty()
                && !Objects.equals(dto.getVillage().trim(), farmer.getVillage())) {
            farmer.setVillage(dto.getVillage().trim());
            changed.add("village");
        }
        if (dto.getPreferredLanguage() != null) {
            String lang = dto.getPreferredLanguage().trim().toLowerCase();
            if ((lang.equals("en") || lang.equals("mr") || lang.equals("hi"))
                    && !Objects.equals(lang, farmer.getPreferredLanguage())) {
                farmer.setPreferredLanguage(lang);
                changed.add("preferredLanguage");
            }
        }

        // B. Land Information
        if (dto.getFarmName() != null && !dto.getFarmName().trim().isEmpty()
                && !Objects.equals(dto.getFarmName().trim(), farm.getFarmName())) {
            farm.setFarmName(dto.getFarmName().trim());
            changed.add("farmName");
        }
        if (dto.getLandUnit() != null) {
            String unit = dto.getLandUnit().trim().toUpperCase();
            if (!Objects.equals(unit, farm.getLandUnit())) {
                farm.setLandUnit(unit);
                changed.add("landUnit");
                affected.add("PRODUCTION_YIELD");
                affected.add("PROFITABILITY");
            }
        }
        if (dto.getTotalArea() != null && !Objects.equals(dto.getTotalArea(), farm.getTotalArea())) {
            farm.setTotalArea(dto.getTotalArea());
            changed.add("totalArea");
            affected.add("PRODUCTION_YIELD");
            affected.add("PROFITABILITY");
        }
        if (dto.getCultivatedArea() != null && !Objects.equals(dto.getCultivatedArea(), farm.getCultivatedArea())) {
            farm.setCultivatedArea(dto.getCultivatedArea());
            changed.add("cultivatedArea");
            affected.add("PRODUCTION_YIELD");
            affected.add("CULTIVATION_COST");
            affected.add("PROFITABILITY");
        }
        if (dto.getIrrigatedArea() != null && !Objects.equals(dto.getIrrigatedArea(), farm.getIrrigatedArea())) {
            farm.setIrrigatedArea(dto.getIrrigatedArea());
            changed.add("irrigatedArea");
            affected.add("WATER_SUITABILITY");
        }
        if (dto.getRainfedArea() != null && !Objects.equals(dto.getRainfedArea(), farm.getRainfedArea())) {
            farm.setRainfedArea(dto.getRainfedArea());
            changed.add("rainfedArea");
            affected.add("WATER_SUITABILITY");
        }
        if (dto.getOwnershipType() != null) farm.setOwnershipType(dto.getOwnershipType().trim());
        if (dto.getLandType() != null) farm.setLandType(dto.getLandType().trim());

        if (dto.getSoilType() != null && !Objects.equals(dto.getSoilType().trim(), farm.getSoilType())) {
            farm.setSoilType(dto.getSoilType().trim());
            changed.add("soilType");
            affected.add("SOIL_SUITABILITY");
            affected.add("CROP_RECOMMENDATION");
        }
        if (dto.getSoilFertility() != null && !Objects.equals(dto.getSoilFertility().trim(), farm.getSoilFertility())) {
            farm.setSoilFertility(dto.getSoilFertility().trim());
            changed.add("soilFertility");
            affected.add("SOIL_SUITABILITY");
            affected.add("PRODUCTION_YIELD");
        }
        if (dto.getSoilPh() != null && !Objects.equals(dto.getSoilPh(), farm.getSoilPh())) {
            farm.setSoilPh(dto.getSoilPh());
        }
        if (dto.getLandSlope() != null) farm.setLandSlope(dto.getLandSlope().trim());

        // C. Irrigation Information
        if (dto.getIrrigationType() != null && !Objects.equals(dto.getIrrigationType().trim(), farm.getIrrigationType())) {
            farm.setIrrigationType(dto.getIrrigationType().trim());
            farm.setDripAvailable(dto.getIrrigationType().toLowerCase().contains("drip"));
            changed.add("irrigationType");
            affected.add("WATER_SUITABILITY");
            affected.add("CROP_RECOMMENDATION");
            affected.add("CULTIVATION_COST");
        }
        if (dto.getWaterAvailability() != null && !Objects.equals(dto.getWaterAvailability().trim(), farm.getWaterAvailability())) {
            farm.setWaterAvailability(dto.getWaterAvailability().trim());
            changed.add("waterAvailability");
            affected.add("WATER_SUITABILITY");
            affected.add("CROP_RECOMMENDATION");
        }
        if (dto.getWaterSource() != null && !Objects.equals(dto.getWaterSource().trim(), farm.getWaterSource())) {
            farm.setWaterSource(dto.getWaterSource().trim());
            changed.add("waterSource");
        }
        if (dto.getIrrigationCycles() != null) farm.setIrrigationCycles(dto.getIrrigationCycles().trim());

        // D. Farming Information
        if (dto.getCurrentCrops() != null && !Objects.equals(dto.getCurrentCrops().trim(), farm.getCurrentCrops())) {
            farm.setCurrentCrops(dto.getCurrentCrops().trim());
            changed.add("currentCrops");
            affected.add("MARKET_PREDICTION");
            affected.add("PRODUCTION_YIELD");
        }
        if (dto.getCropPlanConfirmed() != null && !Objects.equals(dto.getCropPlanConfirmed(), farm.getCropPlanConfirmed())) {
            farm.setCropPlanConfirmed(dto.getCropPlanConfirmed());
            changed.add("cropPlanConfirmed");
            affected.add("MARKET_PREDICTION");
            affected.add("SUPPLY_AGGREGATION");
        }
        if (dto.getPreviousCrops() != null && !Objects.equals(dto.getPreviousCrops().trim(), farm.getPreviousCrops())) {
            farm.setPreviousCrops(dto.getPreviousCrops().trim());
            changed.add("previousCrops");
            affected.add("CROP_RECOMMENDATION");
        }
        if (dto.getCropRotationHistory() != null) farm.setCropRotationHistory(dto.getCropRotationHistory().trim());
        if (dto.getPreferredCrops() != null && !Objects.equals(dto.getPreferredCrops().trim(), farm.getPreferredCrops())) {
            farm.setPreferredCrops(dto.getPreferredCrops().trim());
            changed.add("preferredCrops");
            affected.add("CROP_RECOMMENDATION");
        }
        if (dto.getFarmingExperienceYears() != null) farm.setFarmingExperienceYears(dto.getFarmingExperienceYears());
        if (dto.getFarmingMethod() != null && !Objects.equals(dto.getFarmingMethod().trim(), farm.getFarmingMethod())) {
            farm.setFarmingMethod(dto.getFarmingMethod().trim());
            changed.add("farmingMethod");
            affected.add("CULTIVATION_COST");
        }
        if (dto.getSowingSeason() != null && !Objects.equals(dto.getSowingSeason().trim(), farm.getSowingSeason())) {
            farm.setSowingSeason(dto.getSowingSeason().trim());
            changed.add("sowingSeason");
            affected.add("CROP_RECOMMENDATION");
            affected.add("HARVEST_WINDOW");
        }
        if (dto.getExpectedSowingDate() != null && !Objects.equals(dto.getExpectedSowingDate(), farm.getExpectedSowingDate())) {
            farm.setExpectedSowingDate(dto.getExpectedSowingDate());
            changed.add("expectedSowingDate");
            affected.add("HARVEST_WINDOW");
            affected.add("MARKET_PREDICTION");
        }
        if (dto.getExpectedHarvestPeriod() != null) farm.setExpectedHarvestPeriod(dto.getExpectedHarvestPeriod().trim());

        // E. Additional Information
        if (dto.getFertilizerAvailability() != null) farm.setFertilizerAvailability(dto.getFertilizerAvailability().trim());
        if (dto.getOrganicManureAvailable() != null) farm.setOrganicManureAvailable(dto.getOrganicManureAvailable());
        if (dto.getMachineryAccess() != null) farm.setMachineryAccess(dto.getMachineryAccess().trim());
        if (dto.getFarmingConstraints() != null) farm.setFarmingConstraints(dto.getFarmingConstraints().trim());
        if (dto.getSoilTestReportName() != null) farm.setSoilTestReportName(dto.getSoilTestReportName().trim());
        if (dto.getSoilTestReportData() != null) farm.setSoilTestReportData(dto.getSoilTestReportData());
        if (dto.getTractorAvailable() != null) farm.setTractorAvailable(dto.getTractorAvailable());
        if (dto.getDripAvailable() != null) farm.setDripAvailable(dto.getDripAvailable());
        if (dto.getStorageAvailable() != null) farm.setStorageAvailable(dto.getStorageAvailable());

        farm.setLastChangedParameters(changed.isEmpty() ? null : String.join(",", changed));

        userRepository.save(user);
        farmerRepository.save(farmer);
        Farm savedFarm = farmRepository.save(farm);
        syncPrimaryCurrentCropIfChanged(farmer, savedFarm, changed);
        if (affected.contains("MARKET_PREDICTION") || affected.contains("SUPPLY_AGGREGATION")) {
            MarketService.invalidateAnalysisCache();
        }

        return mapToDto(savedFarm, changed, new ArrayList<>(affected));
    }

    private void syncPrimaryCurrentCropIfChanged(Farmer farmer, Farm farm, List<String> changed) {
        if (currentCropRepository == null || changed == null || !changed.contains("currentCrops")) return;
        String raw = farm.getCurrentCrops();
        if (raw == null || raw.trim().isEmpty()) return;
        String primaryRaw = raw.split(",")[0].trim();
        if (primaryRaw.isEmpty()) return;
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(primaryRaw);

        List<com.kisansetu.entity.FarmerCurrentCrop> existing =
                currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId());
        for (com.kisansetu.entity.FarmerCurrentCrop cc : existing) {
            String st = cc.getCropStatus() != null ? cc.getCropStatus().toUpperCase() : "";
            if (!"HARVESTED".equals(st) && !"CANCELLED".equals(st) && stdCrop.equalsIgnoreCase(cc.getCropName())) {
                return;
            }
        }

        com.kisansetu.entity.FarmerCurrentCrop cc = new com.kisansetu.entity.FarmerCurrentCrop();
        cc.setFarmer(farmer);
        cc.setCropName(stdCrop);
        cc.setVariety("Local");
        cc.setCultivatedArea(farm.getCultivatedArea() != null ? farm.getCultivatedArea() : 1.0);
        cc.setAreaUnit(farm.getLandUnit() != null ? farm.getLandUnit() : "ACRE");
        cc.setDistrict(MarketRecordIngestionService.normalizeDistrict(farmer.getDistrict()));
        cc.setFarmLocation((farmer.getVillage() != null ? farmer.getVillage() + ", " : "") + farmer.getDistrict());
        LocalDate sow = farm.getExpectedSowingDate() != null ? farm.getExpectedSowingDate() : LocalDate.now();
        cc.setSowingDate(sow);
        int dur = AgronomicCatalog.getProfile(stdCrop).durationDays;
        cc.setExpectedHarvestDate(sow.plusDays(dur));
        cc.setSeason(farm.getSowingSeason() != null ? farm.getSowingSeason() : "Rabi");
        cc.setIrrigationMethod(farm.getIrrigationType() != null ? farm.getIrrigationType() : "Drip");
        String initStage = sow.isAfter(LocalDate.now()) ? "PLANNED" : "SOWN";
        cc.setGrowthStage(initStage);
        cc.setCropStatus(initStage);
        cc.setArchivedToPrevious(false);
        cc.setIsDemo(Boolean.TRUE.equals(farmer.getIsDemo()));
        currentCropRepository.save(cc);
    }

    private void validateFarmInput(FarmDto dto, Farm existing) {
        if (dto.getFarmerName() != null && !dto.getFarmerName().trim().isEmpty()) {
            String n = dto.getFarmerName().trim();
            if (n.length() < 2 || n.length() > 120) {
                throw new BadRequestException("Farmer name must be between 2 and 120 characters.");
            }
        }
        if (dto.getMobile() != null && !dto.getMobile().trim().isEmpty()) {
            if (!dto.getMobile().trim().matches("^[6-9]\\d{9}$")) {
                throw new BadRequestException("Mobile number must be a valid 10-digit Indian mobile number.");
            }
        }
        if (dto.getLandUnit() != null) {
            String u = dto.getLandUnit().trim().toUpperCase();
            if (!u.equals("ACRE") && !u.equals("HECTARE")) {
                throw new BadRequestException("Land measurement unit must be ACRE or HECTARE.");
            }
        }
        double total = dto.getTotalArea() != null ? dto.getTotalArea() : existing.getTotalArea();
        double cultivated = dto.getCultivatedArea() != null ? dto.getCultivatedArea() : existing.getCultivatedArea();
        Double irrigated = dto.getIrrigatedArea() != null ? dto.getIrrigatedArea() : existing.getIrrigatedArea();
        Double rainfed = dto.getRainfedArea() != null ? dto.getRainfedArea() : existing.getRainfedArea();

        if (total <= 0 || total > 10000) {
            throw new BadRequestException("Total land area must be greater than 0.");
        }
        if (cultivated <= 0 || cultivated > total + 0.01) {
            throw new BadRequestException("Cultivable land area cannot exceed total land area.");
        }
        if (irrigated != null && irrigated < 0) {
            throw new BadRequestException("Irrigated land area cannot be negative.");
        }
        if (rainfed != null && rainfed < 0) {
            throw new BadRequestException("Rain-fed land area cannot be negative.");
        }
        if (irrigated != null && rainfed != null && (irrigated + rainfed > total + 0.05)) {
            throw new BadRequestException("Sum of irrigated and rain-fed land area cannot exceed total land area.");
        }
        if (dto.getSoilPh() != null && dto.getSoilPh() > 0 && (dto.getSoilPh() < 3.5 || dto.getSoilPh() > 10.5)) {
            throw new BadRequestException("Soil pH must be between 3.5 and 10.5.");
        }
        if (dto.getFarmingExperienceYears() != null && (dto.getFarmingExperienceYears() < 0 || dto.getFarmingExperienceYears() > 80)) {
            throw new BadRequestException("Farming experience must be between 0 and 80 years.");
        }
        if (dto.getExpectedSowingDate() != null && dto.getExpectedSowingDate().isAfter(LocalDate.now().plusYears(2))) {
            throw new BadRequestException("Expected sowing date cannot be more than 2 years in the future.");
        }
    }

    private FarmDto mapToDto(Farm farm, List<String> changed, List<String> affected) {
        Farmer farmer = farm.getFarmer();
        User user = farmer != null ? farmer.getUser() : null;

        FarmDto dto = new FarmDto();
        dto.setId(farm.getId());
        dto.setFarmerId(farmer != null ? farmer.getId() : null);
        if (user != null) {
            dto.setFarmerName(user.getFullName());
            dto.setMobile(user.getMobile());
        }
        if (farmer != null) {
            dto.setState(farmer.getState() != null ? farmer.getState() : "Maharashtra");
            dto.setDistrict(farmer.getDistrict());
            dto.setTaluka(farmer.getTaluka());
            dto.setVillage(farmer.getVillage());
            dto.setPreferredLanguage(farmer.getPreferredLanguage() != null ? farmer.getPreferredLanguage() : "en");
        }
        dto.setFarmName(farm.getFarmName());
        dto.setLandUnit(farm.getLandUnit() != null ? farm.getLandUnit() : "ACRE");
        dto.setTotalArea(farm.getTotalArea());
        dto.setCultivatedArea(farm.getCultivatedArea());
        dto.setIrrigatedArea(farm.getIrrigatedArea());
        dto.setRainfedArea(farm.getRainfedArea());
        dto.setTotalAreaAcres(farm.getTotalAreaInAcres());
        dto.setCultivatedAreaAcres(farm.getCultivatedAreaInAcres());
        dto.setIrrigatedAreaAcres(farm.getIrrigatedAreaInAcres());
        dto.setOwnershipType(farm.getOwnershipType());
        dto.setLandType(farm.getLandType());
        dto.setSoilType(farm.getSoilType());
        dto.setSoilFertility(farm.getSoilFertility());
        dto.setSoilPh(farm.getSoilPh());
        dto.setLandSlope(farm.getLandSlope());
        dto.setIrrigationType(farm.getIrrigationType());
        dto.setWaterAvailability(farm.getWaterAvailability());
        dto.setWaterSource(farm.getWaterSource());
        dto.setIrrigationCycles(farm.getIrrigationCycles());
        dto.setCurrentCrops(farm.getCurrentCrops());
        dto.setCropPlanConfirmed(Boolean.TRUE.equals(farm.getCropPlanConfirmed()));
        dto.setPreviousCrops(farm.getPreviousCrops());
        dto.setCropRotationHistory(farm.getCropRotationHistory());
        dto.setPreferredCrops(farm.getPreferredCrops());
        dto.setFarmingExperienceYears(farm.getFarmingExperienceYears());
        dto.setFarmingMethod(farm.getFarmingMethod());
        dto.setSowingSeason(farm.getSowingSeason());
        dto.setExpectedSowingDate(farm.getExpectedSowingDate());
        dto.setExpectedHarvestPeriod(farm.getExpectedHarvestPeriod());
        dto.setFertilizerAvailability(farm.getFertilizerAvailability());
        dto.setOrganicManureAvailable(farm.getOrganicManureAvailable());
        dto.setMachineryAccess(farm.getMachineryAccess());
        dto.setFarmingConstraints(farm.getFarmingConstraints());
        dto.setSoilTestReportName(farm.getSoilTestReportName());
        dto.setSoilTestReportData(farm.getSoilTestReportData());
        dto.setTractorAvailable(farm.getTractorAvailable());
        dto.setDripAvailable(farm.getDripAvailable());
        dto.setStorageAvailable(farm.getStorageAvailable());
        dto.setCreatedAt(farm.getCreatedAt());
        dto.setUpdatedAt(farm.getUpdatedAt());
        dto.setChangedParameters(changed);
        dto.setAffectedModules(affected);
        dto.setIsDemo(Boolean.TRUE.equals(farm.getIsDemo()) || (farmer != null && Boolean.TRUE.equals(farmer.getIsDemo())));
        return dto;
    }
}
