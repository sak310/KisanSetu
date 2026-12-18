package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.*;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.exception.ResourceNotFoundException;
import com.kisansetu.repository.*;
import com.kisansetu.security.UserPrincipal;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.*;
import java.util.stream.Collectors;

@Service
public class AdminService {

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AdminAuditLogRepository auditLogRepository;

    @Autowired
    private MarketSyncStatusRepository syncStatusRepository;

    @Autowired
    private DataImportLogRepository importLogRepository;

    @Autowired
    private HistoricalMarketPriceRepository historicalPriceRepository;

    @Autowired
    private HistoricalMarketArrivalRepository historicalArrivalRepository;

    @Autowired
    private HistoricalCropProductionRepository historicalProductionRepository;

    @Autowired
    private CropLossApplicationRepository cropLossApplicationRepository;

    @Autowired
    private DataGovMarketSyncService dataGovMarketSyncService;

    @Autowired
    private MarketService marketService;

    @Autowired(required = false)
    private PythonMlClientService pythonMlClientService;

    @Autowired(required = false)
    private FarmPlanAggregationService farmPlanAggregationService;

    @Autowired(required = false)
    private SchemeService schemeService;

    @Autowired(required = false)
    private AgriculturalChatbotService agriculturalChatbotService;

    @Autowired(required = false)
    private FarmerCurrentCropRepository currentCropRepository;

    @Autowired(required = false)
    private FarmerPreviousCropRepository previousCropRepository;

    @Autowired(required = false)
    private FarmerIrrigationLogRepository irrigationLogRepository;

    @Autowired(required = false)
    private FarmerFertilizerLogRepository fertilizerLogRepository;

    @Autowired(required = false)
    private FarmerDiseaseAnalysisRepository diseaseAnalysisRepository;

    @Autowired(required = false)
    private FarmerCropLifecycleService farmerCropLifecycleService;

    @Autowired(required = false)
    private FarmerService farmerService;

    @Autowired(required = false)
    private PlantDiseaseService plantDiseaseService;

    @Autowired(required = false)
    private JdbcTemplate jdbcTemplate;

    @Autowired(required = false)
    private AdminMonitoringService adminMonitoringService;

    @Value("${kisansetu.market.api-key:}")
    private String marketApiKey;

    @Value("${kisansetu.market.daily-resource-id:9ef84268-d588-465a-a308-a864a43d0070}")
    private String dailyResourceId;

    @Value("${kisansetu.ml.enabled:false}")
    private boolean pythonMlEnabled;

    @Value("${kisansetu.ml.service-url:http://localhost:5000/api/v1}")
    private String pythonMlUrl;

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardStats() {
        return getDashboardStats("ALL");
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardStats(String accountScope) {
        if (adminMonitoringService != null) {
            return adminMonitoringService.getDashboardStats(accountScope);
        }
        return Collections.emptyMap();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listFarmers(
            String search,
            String state,
            String district,
            String status,
            String sortBy,
            String sortDir,
            int page,
            int size) {
        return listFarmers(search, state, district, status, null, "ALL", sortBy, sortDir, page, size);
    }

    @Transactional(readOnly = true)
    public Map<String, Object> listFarmers(
            String search,
            String state,
            String district,
            String status,
            String crop,
            String accountType,
            String sortBy,
            String sortDir,
            int page,
            int size) {

        String qSearch = search != null ? search.trim() : "";
        String qState = (state != null && !"ALL".equalsIgnoreCase(state.trim())) ? state.trim() : "";
        String qDistrict = (district != null && !"ALL".equalsIgnoreCase(district.trim())) ? district.trim() : "";
        String qCrop = (crop != null && !"ALL".equalsIgnoreCase(crop.trim())) ? crop.trim() : "";
        Boolean qActive = null;
        if ("ACTIVE".equalsIgnoreCase(status)) qActive = Boolean.TRUE;
        else if ("INACTIVE".equalsIgnoreCase(status)) qActive = Boolean.FALSE;

        Boolean qIsDemo = null;
        if ("DEMO".equalsIgnoreCase(accountType)) qIsDemo = Boolean.TRUE;
        else if ("GENUINE".equalsIgnoreCase(accountType) || "REAL".equalsIgnoreCase(accountType)) qIsDemo = Boolean.FALSE;

        String sortProp = mapSortProperty(sortBy);
        Sort.Direction dir = "asc".equalsIgnoreCase(sortDir) ? Sort.Direction.ASC : Sort.Direction.DESC;
        Pageable pageable = PageRequest.of(Math.max(0, page), Math.min(600, Math.max(1, size)), Sort.by(dir, sortProp));

        Page<Farmer> farmerPage = farmerRepository.searchFarmersFiltered(
                qSearch, qState, qDistrict, qActive, qIsDemo, qCrop, pageable);
        List<Farmer> pageRows = farmerPage.getContent();

        List<Long> pageIds = pageRows.stream().map(Farmer::getId).collect(Collectors.toList());
        Map<Long, Farm> farmMap = new HashMap<>();
        Map<Long, List<String>> curCropsMap = new HashMap<>();
        Map<Long, List<String>> prevCropsMap = new HashMap<>();

        if (!pageIds.isEmpty()) {
            for (Farm farm : farmRepository.findByFarmerIdIn(pageIds)) {
                if (farm.getFarmer() != null) {
                    farmMap.putIfAbsent(farm.getFarmer().getId(), farm);
                }
            }
            if (jdbcTemplate != null) {
                String placeholders = String.join(",", Collections.nCopies(pageIds.size(), "?"));
                Object[] idArgs = pageIds.toArray();
                jdbcTemplate.query(
                        "SELECT farmer_id, crop_name FROM farmer_current_crops " +
                        "WHERE archived_to_previous = FALSE AND farmer_id IN (" + placeholders + ") ORDER BY id DESC",
                        idArgs,
                        rs -> {
                            long fId = rs.getLong(1);
                            String cn = rs.getString(2);
                            if (hasText(cn)) curCropsMap.computeIfAbsent(fId, k -> new ArrayList<>()).add(cn);
                        });
                jdbcTemplate.query(
                        "SELECT farmer_id, crop_name FROM farmer_previous_crops " +
                        "WHERE farmer_id IN (" + placeholders + ") ORDER BY id DESC",
                        idArgs,
                        rs -> {
                            long fId = rs.getLong(1);
                            String cn = rs.getString(2);
                            if (hasText(cn)) prevCropsMap.computeIfAbsent(fId, k -> new ArrayList<>()).add(cn);
                        });
            }
        }

        List<Map<String, Object>> items = pageRows.stream()
                .map(f -> toFarmerSummaryMapBatched(
                        f, farmMap.get(f.getId()), curCropsMap.get(f.getId()), prevCropsMap.get(f.getId())))
                .collect(Collectors.toList());

        List<String> allStates = farmerRepository.findDistinctStates();
        List<String> allDistricts = farmerRepository.findDistinctDistricts();
        List<String> allCrops = jdbcTemplate != null
                ? jdbcTemplate.queryForList("SELECT DISTINCT crop_name FROM farmer_current_crops WHERE archived_to_previous = FALSE ORDER BY crop_name", String.class)
                : Collections.emptyList();

        Map<String, Object> filterOpts = new LinkedHashMap<>();
        filterOpts.put("states", allStates);
        filterOpts.put("districts", allDistricts);
        filterOpts.put("crops", allCrops);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("content", items);
        out.put("page", farmerPage.getNumber());
        out.put("size", farmerPage.getSize());
        out.put("totalElements", farmerPage.getTotalElements());
        out.put("totalPages", farmerPage.getTotalPages());
        out.put("filterOptions", filterOpts);
        return out;
    }

    @Transactional
    public Map<String, Object> getFarmerDetail(Long farmerId, UserPrincipal admin, String ipAddress) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "id", farmerId));
        User user = farmer.getUser();
        if (user == null || !"FARMER".equalsIgnoreCase(user.getRole())) {
            throw new BadRequestException("Requested profile is not a farmer account.");
        }

        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);
        recordAudit(admin, "VIEW_FARMER_DETAIL", "FARMER", String.valueOf(farmerId),
                "Viewed full farmer & farm profile for username=" + user.getUsername(), ipAddress);

        Map<String, Object> personal = new LinkedHashMap<>();
        personal.put("farmerId", farmer.getId());
        personal.put("userId", user.getId());
        personal.put("fullName", user.getFullName());
        personal.put("username", user.getUsername());
        personal.put("mobile", user.getMobile());
        personal.put("email", user.getEmail());
        personal.put("age", farmer.getAge());
        personal.put("preferredLanguage", farmer.getPreferredLanguage());
        personal.put("state", farmer.getState());
        personal.put("district", farmer.getDistrict());
        personal.put("taluka", farmer.getTaluka());
        personal.put("village", farmer.getVillage());
        personal.put("active", !Boolean.FALSE.equals(user.getActive()));
        personal.put("statusLabel", !Boolean.FALSE.equals(user.getActive()) ? "ACTIVE" : "INACTIVE");
        boolean isDemo = Boolean.TRUE.equals(user.getIsDemo()) || Boolean.TRUE.equals(farmer.getIsDemo());
        personal.put("isDemo", isDemo);
        personal.put("accountType", isDemo ? "DEMO" : "GENUINE");
        personal.put("createdAt", user.getCreatedAt() != null ? user.getCreatedAt() : farmer.getCreatedAt());
        personal.put("updatedAt", user.getUpdatedAt());
        boolean hasPhoto = hasText(farmer.getProfilePhotoPath()) || (hasText(farmer.getProfilePhotoUrl()) && !farmer.getProfilePhotoUrl().contains("farmer-profile.jpg"));
        personal.put("hasProfilePhoto", hasPhoto);
        personal.put("profilePhotoApiUrl", hasPhoto ? ("/api/v1/admin/farmers/" + farmer.getId() + "/photo") : null);

        Map<String, Object> farmMap = null;
        if (farm != null) {
            farmMap = new LinkedHashMap<>();
            farmMap.put("farmId", farm.getId());
            farmMap.put("farmName", farm.getFarmName());
            farmMap.put("state", farmer.getState());
            farmMap.put("district", farmer.getDistrict());
            farmMap.put("taluka", farmer.getTaluka());
            farmMap.put("village", farmer.getVillage());
            farmMap.put("landUnit", farm.getLandUnit());
            farmMap.put("totalArea", farm.getTotalArea());
            farmMap.put("totalAreaAcres", farm.getTotalAreaInAcres());
            farmMap.put("cultivatedArea", farm.getCultivatedArea());
            farmMap.put("cultivatedAreaAcres", farm.getCultivatedAreaInAcres());
            farmMap.put("irrigatedArea", farm.getIrrigatedArea());
            farmMap.put("rainfedArea", farm.getRainfedArea());
            farmMap.put("ownershipType", farm.getOwnershipType());
            farmMap.put("landType", farm.getLandType());
            farmMap.put("soilType", farm.getSoilType());
            farmMap.put("soilFertility", farm.getSoilFertility());
            farmMap.put("soilPh", farm.getSoilPh());
            farmMap.put("landSlope", farm.getLandSlope());
            farmMap.put("irrigationType", farm.getIrrigationType());
            farmMap.put("waterAvailability", farm.getWaterAvailability());
            farmMap.put("waterSource", farm.getWaterSource());
            farmMap.put("irrigationCycles", farm.getIrrigationCycles());
            farmMap.put("currentCrops", farm.getCurrentCrops());
            farmMap.put("previousCrops", farm.getPreviousCrops());
            farmMap.put("cropRotationHistory", farm.getCropRotationHistory());
            farmMap.put("preferredCrops", farm.getPreferredCrops());
            farmMap.put("farmingExperienceYears", farm.getFarmingExperienceYears());
            farmMap.put("farmingMethod", farm.getFarmingMethod());
            farmMap.put("sowingSeason", farm.getSowingSeason());
            farmMap.put("expectedSowingDate", farm.getExpectedSowingDate());
            farmMap.put("expectedHarvestPeriod", farm.getExpectedHarvestPeriod());
            farmMap.put("fertilizerAvailability", farm.getFertilizerAvailability());
            farmMap.put("organicManureAvailable", farm.getOrganicManureAvailable());
            farmMap.put("machineryAccess", farm.getMachineryAccess());
            farmMap.put("tractorAvailable", farm.getTractorAvailable());
            farmMap.put("dripAvailable", farm.getDripAvailable());
            farmMap.put("storageAvailable", farm.getStorageAvailable());
            farmMap.put("farmingConstraints", farm.getFarmingConstraints());
            farmMap.put("soilTestReportName", farm.getSoilTestReportName());
            farmMap.put("createdAt", farm.getCreatedAt());
            farmMap.put("updatedAt", farm.getUpdatedAt());
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("personal", personal);
        out.put("farm", farmMap);

        List<FarmerCurrentCrop> curCrops = currentCropRepository != null
                ? currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(farmer.getId())
                : Collections.emptyList();
        List<FarmerPreviousCrop> prevCrops = previousCropRepository != null
                ? previousCropRepository.findByFarmerIdOrderByHarvestDateDescCreatedAtDesc(farmer.getId())
                : Collections.emptyList();
        Map<String, Object> progress = farmerCropLifecycleService != null
                ? farmerCropLifecycleService.getFarmingProgressForFarmerId(farmer.getId())
                : Collections.emptyMap();

        List<FarmerIrrigationLog> irrLogs = irrigationLogRepository != null
                ? irrigationLogRepository.findByFarmerIdOrderByIrrigationDateDescCreatedAtDesc(farmer.getId())
                : Collections.emptyList();
        List<FarmerFertilizerLog> fertLogs = fertilizerLogRepository != null
                ? fertilizerLogRepository.findByFarmerIdOrderByApplicationDateDescCreatedAtDesc(farmer.getId())
                : Collections.emptyList();

        List<Map<String, Object>> diseaseList = new ArrayList<>();
        if (diseaseAnalysisRepository != null) {
            for (FarmerDiseaseAnalysis d : diseaseAnalysisRepository.findByFarmerIdOrderByAnalysisDateDesc(farmer.getId())) {
                Map<String, Object> dm = new LinkedHashMap<>();
                dm.put("id", d.getId());
                dm.put("selectedCrop", d.getSelectedCrop());
                dm.put("identifiedCrop", d.getIdentifiedCrop());
                dm.put("predictedDisease", d.getPredictedDisease());
                dm.put("diseaseKey", d.getDiseaseKey());
                dm.put("confidencePct", d.getConfidencePct());
                dm.put("isHealthy", d.getIsHealthy());
                dm.put("reliable", d.getReliable());
                dm.put("modelArchitecture", d.getModelArchitecture());
                dm.put("farmerFeedback", d.getFarmerFeedback());
                dm.put("analysisDate", d.getAnalysisDate());
                dm.put("adminImageUrl", hasText(d.getImagePath()) ? ("/api/v1/admin/farmers/" + farmer.getId() + "/diseases/image/" + d.getId()) : null);
                diseaseList.add(dm);
            }
        }

        Map<String, Object> activity = new LinkedHashMap<>();
        activity.put("irrigationLogsCount", irrLogs.size());
        activity.put("fertilizerLogsCount", fertLogs.size());
        activity.put("recentIrrigationLogs", irrLogs.stream().limit(10).collect(Collectors.toList()));
        activity.put("recentFertilizerLogs", fertLogs.stream().limit(10).collect(Collectors.toList()));

        out.put("currentCrops", curCrops);
        out.put("previousCrops", prevCrops);
        out.put("farmingProgress", progress);
        out.put("activitySummary", activity);
        out.put("diseaseHistory", diseaseList);
        return out;
    }

    @Transactional(readOnly = true)
    public FarmerService.ProtectedPhotoPayload getFarmerProfilePhotoForAdmin(Long farmerId) {
        if (farmerService == null) {
            throw new ResourceNotFoundException("ProfilePhoto", "farmerId", farmerId);
        }
        return farmerService.loadProtectedProfilePhotoByFarmerId(farmerId);
    }

    @Transactional(readOnly = true)
    public PlantDiseaseService.ProtectedImagePayload getFarmerDiseaseImageForAdmin(Long farmerId, Long analysisId) {
        if (plantDiseaseService == null) {
            throw new ResourceNotFoundException("DiseaseImage", "id", analysisId);
        }
        return plantDiseaseService.getProtectedImageForFarmerId(farmerId, analysisId);
    }

    @Transactional
    public Map<String, Object> updateFarmerStatus(
            Long farmerId,
            boolean active,
            String reason,
            UserPrincipal admin,
            String ipAddress) {
        Farmer farmer = farmerRepository.findById(farmerId)
                .orElseThrow(() -> new ResourceNotFoundException("Farmer", "id", farmerId));
        User user = farmer.getUser();
        if (user == null || !"FARMER".equalsIgnoreCase(user.getRole())) {
            throw new BadRequestException("Only farmer accounts can be modified here.");
        }

        boolean previous = !Boolean.FALSE.equals(user.getActive());
        user.setActive(active);
        userRepository.save(user);

        String action = active ? "ACTIVATE_FARMER" : "DEACTIVATE_FARMER";
        String detail = String.format("Changed status for %s (id=%d) from %s to %s%s",
                user.getUsername(), farmerId, previous ? "ACTIVE" : "INACTIVE", active ? "ACTIVE" : "INACTIVE",
                hasText(reason) ? " | Reason: " + reason.trim() : "");
        recordAudit(admin, action, "FARMER", String.valueOf(farmerId), detail, ipAddress);

        Farm farm = farmRepository.findFirstByFarmerId(farmer.getId()).orElse(null);
        return toFarmerSummaryMap(farmer, farm);
    }

    @Transactional
    public String exportPermittedFarmersCsv(
            String search,
            String state,
            String district,
            String status,
            UserPrincipal admin,
            String ipAddress) {
        String qSearch = search != null ? search.trim() : "";
        String qState = (state != null && !"ALL".equalsIgnoreCase(state.trim())) ? state.trim() : "";
        String qDistrict = (district != null && !"ALL".equalsIgnoreCase(district.trim())) ? district.trim() : "";
        Boolean qActive = null;
        if ("ACTIVE".equalsIgnoreCase(status)) qActive = Boolean.TRUE;
        else if ("INACTIVE".equalsIgnoreCase(status)) qActive = Boolean.FALSE;

        Page<Farmer> page = farmerRepository.searchFarmers(
                qSearch, qState, qDistrict, qActive, PageRequest.of(0, 2000, Sort.by(Sort.Direction.DESC, "createdAt")));

        recordAudit(admin, "EXPORT_FARMERS_CSV", "FARMER_EXPORT", "count=" + page.getNumberOfElements(),
                "Exported permitted farmer CSV (no passwords or hashes included)", ipAddress);

        StringBuilder sb = new StringBuilder();
        sb.append("farmer_id,username,full_name,email,mobile,state,district,taluka,village,account_status,registered_at,farm_name,total_area,land_unit,irrigated_area,rainfed_area,soil_type,irrigation_type,current_crops,preferred_crops,sowing_season\n");
        for (Farmer f : page.getContent()) {
            User u = f.getUser();
            Farm farm = farmRepository.findFirstByFarmerId(f.getId()).orElse(null);
            boolean act = u != null && !Boolean.FALSE.equals(u.getActive());
            sb.append(f.getId()).append(',')
              .append(csvEsc(u != null ? u.getUsername() : "")).append(',')
              .append(csvEsc(u != null ? u.getFullName() : "")).append(',')
              .append(csvEsc(u != null ? u.getEmail() : "")).append(',')
              .append(csvEsc(u != null ? u.getMobile() : "")).append(',')
              .append(csvEsc(f.getState())).append(',')
              .append(csvEsc(f.getDistrict())).append(',')
              .append(csvEsc(f.getTaluka())).append(',')
              .append(csvEsc(f.getVillage())).append(',')
              .append(act ? "ACTIVE" : "INACTIVE").append(',')
              .append(u != null && u.getCreatedAt() != null ? u.getCreatedAt() : "").append(',')
              .append(csvEsc(farm != null ? farm.getFarmName() : "")).append(',')
              .append(farm != null && farm.getTotalArea() != null ? farm.getTotalArea() : "").append(',')
              .append(csvEsc(farm != null ? farm.getLandUnit() : "")).append(',')
              .append(farm != null && farm.getIrrigatedArea() != null ? farm.getIrrigatedArea() : "").append(',')
              .append(farm != null && farm.getRainfedArea() != null ? farm.getRainfedArea() : "").append(',')
              .append(csvEsc(farm != null ? farm.getSoilType() : "")).append(',')
              .append(csvEsc(farm != null ? farm.getIrrigationType() : "")).append(',')
              .append(csvEsc(farm != null ? farm.getCurrentCrops() : "")).append(',')
              .append(csvEsc(farm != null ? farm.getPreferredCrops() : "")).append(',')
              .append(csvEsc(farm != null ? farm.getSowingSeason() : ""))
              .append('\n');
        }
        return sb.toString();
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMarketApiMonitoring() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("providerName", "Government of India Open Government Data (OGD) / AGMARKNET");
        out.put("resourceId", dailyResourceId);
        out.put("endpointUrl", "https://api.data.gov.in/resource/" + dailyResourceId);
        out.put("apiKeyConfigured", hasText(marketApiKey));

        MarketSyncStatus lastSuccess = syncStatusRepository.findTopByLastSuccessfulSyncAtIsNotNullOrderByLastSuccessfulSyncAtDesc().orElse(null);
        MarketSyncStatus latestAttempt = syncStatusRepository.findTopByOrderByLastSyncAttemptAtDesc().orElse(null);
        List<MarketSyncStatus> recentSyncs = syncStatusRepository.findTop20ByOrderByLastSyncAttemptAtDesc();

        long arrivalRows = historicalArrivalRepository.count();
        out.put("lastSuccessfulSync", lastSuccess);
        out.put("latestSyncAttempt", latestAttempt);
        out.put("recentSyncAttempts", recentSyncs);
        out.put("recentImportLogs", importLogRepository.findTop50ByOrderByImportedAtDesc().stream().limit(20).collect(Collectors.toList()));
        out.put("totalPriceRecords", historicalPriceRepository.count());
        out.put("totalArrivalRecords", arrivalRows);
        out.put("arrivalDataAvailable", arrivalRows > 0);
        out.put("arrivalDataStatus", arrivalRows > 0
                ? "Verified positive arrival records present"
                : "Arrival data unavailable (official OGD resource 9ef84268 omits arrival quantities)");
        if (schemeService != null) {
            out.put("schemeSourcesStatus", schemeService.getSchemeSourcesStatus());
        }
        if (agriculturalChatbotService != null) {
            out.put("chatbotHealth", agriculturalChatbotService.getHealthStatus());
        }
        return out;
    }

    @Transactional
    public MarketSyncStatus triggerAdminMarketSync(String state, String district, UserPrincipal admin, String ipAddress) {
        MarketSyncStatus st = dataGovMarketSyncService.syncDailyPrices(true, state, district, null, null, null, null);
        recordAudit(admin, "TRIGGER_OGD_SYNC", "MARKET_API", dailyResourceId,
                "Triggered live OGD sync (state=" + nonBlank(state, "Maharashtra") + ", status=" + st.getStatus()
                        + ", fetched=" + st.getRecordsFetched() + ", inserted=" + st.getRecordsInserted() + ")",
                ipAddress);
        return st;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getMlModelMonitoring() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("externalMlEnabled", pythonMlEnabled);
        out.put("externalMlServiceUrl", pythonMlUrl);
        out.put("mlDatasetReadyRecords", historicalPriceRepository.count());

        List<Map<String, Object>> models = new ArrayList<>();

        // 1. Active production statistical forecaster with real chronological evaluation
        List<Map<String, Object>> evalRows = new ArrayList<>();
        String[] sampleCrops = {"Onion", "Wheat", "Soybean", "Tomato", "Gram"};
        for (String crop : sampleCrops) {
            MarketAnalysisDto a = marketService.analyzeCropMarket(crop, "Pune", 3);
            if (a != null && Boolean.TRUE.equals(a.getEvaluationAvailable()) && a.getEvaluationMae() != null) {
                Map<String, Object> em = new LinkedHashMap<>();
                em.put("crop", a.getCropName());
                em.put("district", a.getMarketDistrict());
                em.put("mandi", a.getMarketName());
                em.put("method", a.getForecastMethod());
                em.put("sampleCount", a.getEvaluationSampleCount());
                em.put("mae", a.getEvaluationMae());
                em.put("rmse", a.getEvaluationRmse());
                em.put("mse", a.getEvaluationRmse() != null ? round2(a.getEvaluationRmse() * a.getEvaluationRmse()) : null);
                em.put("mapePct", a.getEvaluationMapePct());
                em.put("splitDescription", a.getEvaluationSplitDescription());
                evalRows.add(em);
            }
        }

        Map<String, Object> statModel = new LinkedHashMap<>();
        statModel.put("modelName", "Holt Damped Weighted MA + Seasonal Forecaster");
        statModel.put("type", "Statistical Time-Series (Connected to Market Prediction & Supply Chain)");
        statModel.put("version", "v1.4-statistical");
        statModel.put("status", "ACTIVE");
        statModel.put("deployed", true);
        statModel.put("trainedOrEvaluatedAt", LocalDate.now().toString());
        statModel.put("metricsAvailable", !evalRows.isEmpty());
        if (!evalRows.isEmpty()) {
            statModel.put("mae", evalRows.get(0).get("mae"));
            statModel.put("rmse", evalRows.get(0).get("rmse"));
            statModel.put("mse", evalRows.get(0).get("mse"));
            statModel.put("mapePct", evalRows.get(0).get("mapePct"));
        }
        models.add(statModel);

        Map<String, Object> mlHealth = pythonMlClientService != null ? pythonMlClientService.getHealth() : Collections.emptyMap();
        Map<String, Object> mlSummary = pythonMlClientService != null ? pythonMlClientService.getModelsSummary() : Collections.emptyMap();
        boolean pyUp = "UP".equalsIgnoreCase(String.valueOf(mlHealth.get("status")));
        out.put("pythonMlHealth", mlHealth);
        out.put("pythonMlSummary", mlSummary);
        if (farmPlanAggregationService != null) {
            out.put("confirmedFarmerPlanSummary", farmPlanAggregationService.getDistrictSummaryMetrics(null));
        }

        if (pyUp && mlSummary.get("modelRegistry") instanceof Map) {
            @SuppressWarnings("unchecked")
            Map<String, Object> reg = (Map<String, Object>) mlSummary.get("modelRegistry");
            @SuppressWarnings("unchecked")
            Map<String, Object> regModels = reg.get("models") instanceof Map ? (Map<String, Object>) reg.get("models") : Collections.emptyMap();
            String trainedAt = reg.get("trained_at") != null ? String.valueOf(reg.get("trained_at")) : null;
            String ver = reg.get("model_version") != null ? String.valueOf(reg.get("model_version")) : "v1.0.0-ml";

            if (regModels.get("market_price") instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> pg = (Map<String, Object>) regModels.get("market_price");
                String bestAlg = pg.get("global_best_model") != null ? String.valueOf(pg.get("global_best_model")) : "ExtraTreesRegressor";
                @SuppressWarnings("unchecked")
                Map<String, Object> candidates = pg.get("global_candidates") instanceof Map ? (Map<String, Object>) pg.get("global_candidates") : Collections.emptyMap();
                @SuppressWarnings("unchecked")
                Map<String, Object> bestEntry = candidates.get(bestAlg) instanceof Map ? (Map<String, Object>) candidates.get(bestAlg) : Collections.emptyMap();
                @SuppressWarnings("unchecked")
                Map<String, Object> tm = bestEntry.get("test") instanceof Map ? (Map<String, Object>) bestEntry.get("test") : Collections.emptyMap();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("modelName", "Model A (Global Price): " + bestAlg);
                m.put("type", "Machine Learning (6 Algorithms Benchmarked)");
                m.put("version", ver);
                m.put("status", String.valueOf(pg.getOrDefault("status", "ACTIVE")));
                m.put("deployed", true);
                m.put("trainedOrEvaluatedAt", trainedAt);
                m.put("mae", tm.get("mae"));
                m.put("mse", tm.get("mse"));
                m.put("rmse", tm.get("rmse"));
                m.put("r2", tm.get("r2"));
                m.put("note", "Trained on 2021-2024, Val 2025, Test 2026 holdout + "
                        + pg.getOrDefault("crop_specific_count", mlHealth.getOrDefault("cropSpecificModelsLoaded", 0))
                        + " crop-specific models.");
                models.add(m);
            }

            if (regModels.get("market_arrivals") instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> arr = (Map<String, Object>) regModels.get("market_arrivals");
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("modelName", "Model B (Market Arrivals Forecaster)");
                m.put("type", "Machine Learning (Arrivals Target)");
                m.put("version", ver);
                m.put("status", String.valueOf(arr.getOrDefault("status", "INSUFFICIENT_DATA")));
                m.put("deployed", false);
                m.put("trainedOrEvaluatedAt", trainedAt);
                m.put("note", String.valueOf(arr.getOrDefault("reason", "0 genuine arrival records in official OGD/AGMARKNET CSVs.")));
                models.add(m);
            }

            if (regModels.get("district_supply_and_weather") instanceof Map) {
                @SuppressWarnings("unchecked")
                Map<String, Object> sw = (Map<String, Object>) regModels.get("district_supply_and_weather");
                String bestSw = sw.get("best_model") != null ? String.valueOf(sw.get("best_model")) : "GradientBoostingRegressor";
                @SuppressWarnings("unchecked")
                Map<String, Object> candidates = sw.get("candidates") instanceof Map ? (Map<String, Object>) sw.get("candidates") : Collections.emptyMap();
                @SuppressWarnings("unchecked")
                Map<String, Object> bestEntry = candidates.get(bestSw) instanceof Map ? (Map<String, Object>) candidates.get(bestSw) : Collections.emptyMap();
                @SuppressWarnings("unchecked")
                Map<String, Object> tm = bestEntry.get("test") instanceof Map ? (Map<String, Object>) bestEntry.get("test") : Collections.emptyMap();
                Map<String, Object> m = new LinkedHashMap<>();
                m.put("modelName", "Models C & D (Supply, Yield & Weather Impact): " + bestSw);
                m.put("type", "Machine Learning (DES APY + Open-Meteo Seasonal Weather)");
                m.put("version", ver);
                m.put("status", String.valueOf(sw.getOrDefault("status", "ACTIVE")));
                m.put("deployed", true);
                m.put("trainedOrEvaluatedAt", trainedAt);
                m.put("mae", tm.get("mae"));
                m.put("mse", tm.get("mse"));
                m.put("rmse", tm.get("rmse"));
                m.put("r2", tm.get("r2"));
                m.put("note", String.valueOf(sw.getOrDefault("data_staleness_notice",
                        "Trained on 1997-2014 verified DES production + Open-Meteo seasonal weather across 35 districts.")));
                models.add(m);
            }
        } else {
            Map<String, Object> rfModel = new LinkedHashMap<>();
            rfModel.put("modelName", "KisanSetu Python ML Service (scikit-learn + XGBoost)");
            rfModel.put("type", "Machine Learning Microservice");
            rfModel.put("version", "v1.0.0-ml");
            rfModel.put("status", pythonMlEnabled ? String.valueOf(mlHealth.getOrDefault("status", "UNREACHABLE")) : "DISABLED");
            rfModel.put("deployed", false);
            rfModel.put("trainedOrEvaluatedAt", null);
            rfModel.put("metricsAvailable", false);
            rfModel.put("note", "Python ML service unreachable on " + pythonMlUrl + ". Automatic statistical fallback active.");
            models.add(rfModel);
        }

        out.put("models", models);
        out.put("cropEvaluations", evalRows);
        return out;
    }

    public Map<String, Object> triggerMlTraining(boolean refreshWeather, UserPrincipal admin, String ipAddress) {
        Map<String, Object> result = pythonMlClientService != null
                ? pythonMlClientService.triggerTraining(refreshWeather)
                : Collections.singletonMap("accepted", false);
        recordAudit(admin, "TRIGGER_ML_TRAINING", "ML_PIPELINE", "v1.0.0-ml",
                "Admin triggered background ML dataset rebuild & multi-algorithm training (refreshWeather="
                        + refreshWeather + ", accepted=" + result.get("accepted") + ")",
                ipAddress);
        return result;
    }

    public Map<String, Object> getMlTrainingStatus() {
        return pythonMlClientService != null
                ? pythonMlClientService.getTrainingStatus()
                : Collections.singletonMap("status", "UNAVAILABLE");
    }

    public Map<String, Object> getMlDataCoverage() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("databasePriceRecords", historicalPriceRepository.count());
        out.put("databaseArrivalRecords", historicalArrivalRepository.count());
        out.put("databaseProductionRecords", historicalProductionRepository.count());
        if (farmPlanAggregationService != null) {
            out.put("confirmedFarmerPlans", farmPlanAggregationService.getDistrictSummaryMetrics(null));
        }
        if (pythonMlClientService != null) {
            out.put("pythonSummary", pythonMlClientService.getModelsSummary());
        }
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getSystemAnalytics() {
        List<Farmer> farmers = farmerRepository.findAllFarmersWithUser();
        Map<Long, Farm> farmByFarmerId = new HashMap<>();
        for (Farm farm : farmRepository.findAll()) {
            if (farm.getFarmer() != null) {
                farmByFarmerId.putIfAbsent(farm.getFarmer().getId(), farm);
            }
        }
        Map<String, Long> regByMonth = new TreeMap<>();
        Map<String, Map<String, Long>> distCropPrefs = new LinkedHashMap<>();

        for (Farmer f : farmers) {
            User u = f.getUser();
            LocalDateTime dt = (u != null && u.getCreatedAt() != null) ? u.getCreatedAt() : f.getCreatedAt();
            if (dt != null) {
                String ym = YearMonth.from(dt).toString();
                regByMonth.put(ym, regByMonth.getOrDefault(ym, 0L) + 1L);
            }
            String dist = nonBlank(f.getDistrict(), "Unspecified");
            Farm farm = farmByFarmerId.get(f.getId());
            if (farm != null) {
                Set<String> cSet = new LinkedHashSet<>();
                addCommaTokens(cSet, farm.getPreferredCrops());
                addCommaTokens(cSet, farm.getCurrentCrops());
                Map<String, Long> map = distCropPrefs.computeIfAbsent(dist, k -> new LinkedHashMap<>());
                for (String c : cSet) {
                    map.put(c, map.getOrDefault(c, 0L) + 1L);
                }
            }
        }

        List<Map<String, Object>> districtProductionTop = Collections.emptyList();
        if (jdbcTemplate != null) {
            districtProductionTop = jdbcTemplate.queryForList(
                    "SELECT d.district_name AS district, COUNT(*) AS records, MAX(h.agricultural_year) AS latest_year, " +
                    "ROUND(AVG(h.yield_per_hectare), 1) AS avg_yield_kg_ha " +
                    "FROM historical_crop_production h INNER JOIN district_master d ON h.district_id = d.district_id " +
                    "GROUP BY d.district_name ORDER BY COUNT(*) DESC LIMIT 10");
        }

        List<CropLossApplication> claims = cropLossApplicationRepository.findAll();
        Map<String, Long> claimsByStatus = new LinkedHashMap<>();
        for (CropLossApplication c : claims) {
            String s = nonBlank(c.getStatus(), "UNDER_REVIEW");
            claimsByStatus.put(s, claimsByStatus.getOrDefault(s, 0L) + 1L);
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("registrationTrends", regByMonth.entrySet().stream()
                .map(e -> kv("period", e.getKey(), "count", e.getValue()))
                .collect(Collectors.toList()));
        out.put("districtCropPreferences", distCropPrefs);
        out.put("totalDesProductionRecords", historicalProductionRepository.count());
        out.put("regionalProductionStats", districtProductionTop);
        out.put("totalCropLossApplications", claims.size());
        out.put("cropLossByStatus", claimsByStatus);
        out.put("predictionUsageTracked", false);
        out.put("predictionUsageStatus", "PENDING - API request telemetry not persisted yet");
        return out;
    }

    @Transactional(readOnly = true)
    public Page<AdminAuditLog> getAuditLogs(int page, int size) {
        return auditLogRepository.findAllByOrderByCreatedAtDesc(
                PageRequest.of(Math.max(0, page), Math.min(50, Math.max(1, size))));
    }

    private void recordAudit(UserPrincipal admin, String actionType, String targetType, String targetId, String details, String ip) {
        AdminAuditLog entry = new AdminAuditLog();
        entry.setAdminUserId(admin != null ? admin.getId() : 0L);
        entry.setAdminUsername(admin != null ? admin.getUsername() : "system");
        entry.setActionType(actionType);
        entry.setTargetType(targetType);
        entry.setTargetId(targetId);
        entry.setDetails(details != null && details.length() > 950 ? details.substring(0, 950) : details);
        entry.setIpAddress(ip);
        auditLogRepository.save(entry);
    }

    private Map<String, Object> toFarmerSummaryMapBatched(
            Farmer f,
            Farm farm,
            List<String> curCropNames,
            List<String> prevCropNames) {
        User u = f.getUser();
        boolean active = u != null && !Boolean.FALSE.equals(u.getActive());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("farmerId", f.getId());
        m.put("userId", u != null ? u.getId() : null);
        m.put("fullName", u != null ? u.getFullName() : "Farmer");
        m.put("username", u != null ? u.getUsername() : "--");
        m.put("mobile", u != null ? u.getMobile() : null);
        m.put("email", u != null ? u.getEmail() : null);
        m.put("state", f.getState());
        m.put("district", f.getDistrict());
        m.put("taluka", f.getTaluka());
        m.put("village", f.getVillage());
        m.put("active", active);
        m.put("statusLabel", active ? "ACTIVE" : "INACTIVE");
        boolean isDemo = (u != null && Boolean.TRUE.equals(u.getIsDemo())) || Boolean.TRUE.equals(f.getIsDemo());
        m.put("isDemo", isDemo);
        m.put("accountType", isDemo ? "DEMO" : "GENUINE");
        m.put("createdAt", (u != null && u.getCreatedAt() != null) ? u.getCreatedAt() : f.getCreatedAt());

        List<String> curList = curCropNames != null ? curCropNames : Collections.emptyList();
        List<String> prevList = prevCropNames != null ? prevCropNames : Collections.emptyList();
        m.put("currentCropCount", curList.size());
        if (!curList.isEmpty()) m.put("currentCropNames", String.join(", ", curList));
        m.put("previousCropCount", prevList.size());
        if (!prevList.isEmpty()) m.put("previousCropNames", prevList.stream().limit(4).collect(Collectors.joining(", ")));

        if (farm != null) {
            m.put("farmName", farm.getFarmName());
            m.put("totalArea", farm.getTotalArea());
            m.put("landUnit", farm.getLandUnit());
            m.put("totalAreaAcres", farm.getTotalAreaInAcres());
            m.put("soilType", farm.getSoilType());
            m.put("irrigationType", farm.getIrrigationType());
            m.put("currentCrops", farm.getCurrentCrops());
            m.put("preferredCrops", farm.getPreferredCrops());
        }
        return m;
    }

    private Map<String, Object> toFarmerSummaryMap(Farmer f, Farm farm) {
        User u = f.getUser();
        boolean active = u != null && !Boolean.FALSE.equals(u.getActive());
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("farmerId", f.getId());
        m.put("userId", u != null ? u.getId() : null);
        m.put("fullName", u != null ? u.getFullName() : "");
        m.put("username", u != null ? u.getUsername() : "");
        m.put("email", u != null ? u.getEmail() : null);
        m.put("mobile", u != null ? u.getMobile() : "");
        m.put("state", f.getState());
        m.put("district", f.getDistrict());
        m.put("taluka", f.getTaluka());
        m.put("village", f.getVillage());
        m.put("active", active);
        m.put("statusLabel", active ? "ACTIVE" : "INACTIVE");
        boolean isDemo = (u != null && Boolean.TRUE.equals(u.getIsDemo())) || Boolean.TRUE.equals(f.getIsDemo());
        m.put("isDemo", isDemo);
        m.put("accountType", isDemo ? "DEMO" : "GENUINE");
        m.put("createdAt", (u != null && u.getCreatedAt() != null) ? u.getCreatedAt() : f.getCreatedAt());
        if (currentCropRepository != null) {
            List<FarmerCurrentCrop> activeCrops = currentCropRepository.findByFarmerIdAndArchivedToPreviousFalseOrderByCreatedAtDesc(f.getId());
            m.put("currentCropCount", activeCrops.size());
            if (!activeCrops.isEmpty()) {
                m.put("currentCropNames", activeCrops.stream().map(FarmerCurrentCrop::getCropName).collect(Collectors.joining(", ")));
            }
        }
        if (previousCropRepository != null) {
            List<FarmerPreviousCrop> pastCrops = previousCropRepository.findByFarmerIdOrderByHarvestDateDescCreatedAtDesc(f.getId());
            m.put("previousCropCount", pastCrops.size());
            if (!pastCrops.isEmpty()) {
                m.put("previousCropNames", pastCrops.stream().map(FarmerPreviousCrop::getCropName).collect(Collectors.joining(", ")));
            }
        }
        if (farm != null) {
            m.put("farmName", farm.getFarmName());
            m.put("totalArea", farm.getTotalArea());
            m.put("landUnit", farm.getLandUnit());
            m.put("totalAreaAcres", farm.getTotalAreaInAcres());
            m.put("soilType", farm.getSoilType());
            m.put("irrigationType", farm.getIrrigationType());
            m.put("currentCrops", farm.getCurrentCrops());
            m.put("preferredCrops", farm.getPreferredCrops());
        }
        return m;
    }

    private String mapSortProperty(String sortBy) {
        if ("fullName".equalsIgnoreCase(sortBy)) return "u.fullName";
        if ("username".equalsIgnoreCase(sortBy)) return "u.username";
        if ("district".equalsIgnoreCase(sortBy)) return "district";
        if ("state".equalsIgnoreCase(sortBy)) return "state";
        if ("active".equalsIgnoreCase(sortBy)) return "u.active";
        return "createdAt";
    }

    private List<Map<String, Object>> toSortedCountList(Map<String, Long> map, int limit) {
        return map.entrySet().stream()
                .sorted((a, b) -> Long.compare(b.getValue(), a.getValue()))
                .limit(limit)
                .map(e -> kv("name", e.getKey(), "count", e.getValue()))
                .collect(Collectors.toList());
    }

    private void addCommaTokens(Set<String> set, String raw) {
        if (!hasText(raw)) return;
        for (String p : raw.split(",")) {
            String t = p.trim();
            if (!t.isEmpty()) set.add(t);
        }
    }

    private Map<String, Object> kv(String k1, Object v1, String k2, Object v2) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(k1, v1);
        m.put(k2, v2);
        return m;
    }

    private boolean hasText(String s) { return s != null && !s.trim().isEmpty(); }
    private String nonBlank(String s, String def) { return hasText(s) ? s.trim() : def; }
    private double round2(double v) { return Math.round(v * 100.0) / 100.0; }
    private String csvEsc(String s) { return s == null ? "" : "\"" + s.replace("\"", "\"\"") + "\""; }
}
