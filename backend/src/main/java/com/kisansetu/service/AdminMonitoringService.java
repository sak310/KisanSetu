package com.kisansetu.service;

import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.entity.FarmerCurrentCrop;
import com.kisansetu.entity.HistoricalCropProduction;
import com.kisansetu.repository.CropMasterRepository;
import com.kisansetu.repository.FarmerRepository;
import com.kisansetu.repository.HistoricalCropProductionRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Aggregated Admin Portal analytics for Dashboard KPIs/Charts, Crop Statistics & Production
 * Monitoring, and Supply Chain & Market Monitoring.
 * Uses SQL projections / aggregate queries to avoid loading full farmer entities into memory,
 * deduplicates distinct farmers on multi-plot crops, excludes planned/harvested/cancelled from active
 * growing statistics, and clearly separates genuine vs demo data and DES actuals vs estimates.
 */
@Service
public class AdminMonitoringService {

    private static final double HA_TO_ACRE = 2.47105;
    private static final double ACRE_TO_HA = 1.0 / 2.47105;
    private static final DateTimeFormatter MONTH_FMT = DateTimeFormatter.ofPattern("MMM yyyy", Locale.ENGLISH);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private HistoricalCropProductionRepository historicalCropProductionRepository;

    @Autowired
    private CropMasterRepository cropMasterRepository;

    @Autowired
    private MarketService marketService;

    @Transactional(readOnly = true)
    public Map<String, Object> getDashboardStats(String accountScopeRaw) {
        String scope = normalizeScope(accountScopeRaw, "ALL");
        String userDemoClause = scopeClauseOnUsersAndFarmers(scope, "u", "f");

        Map<String, Object> farmerCounts = jdbcTemplate.queryForMap(
                "SELECT " +
                "COUNT(*) AS total_farmers, " +
                "COALESCE(SUM(CASE WHEN u.active IS NULL OR u.active = TRUE THEN 1 ELSE 0 END), 0) AS active_farmers, " +
                "COALESCE(SUM(CASE WHEN u.active = FALSE THEN 1 ELSE 0 END), 0) AS inactive_farmers, " +
                "COALESCE(SUM(CASE WHEN COALESCE(u.is_demo, FALSE) = TRUE OR COALESCE(f.is_demo, FALSE) = TRUE THEN 1 ELSE 0 END), 0) AS demo_farmers, " +
                "COALESCE(SUM(CASE WHEN COALESCE(u.is_demo, FALSE) = FALSE AND COALESCE(f.is_demo, FALSE) = FALSE THEN 1 ELSE 0 END), 0) AS genuine_farmers " +
                "FROM farmers f INNER JOIN users u ON f.user_id = u.id WHERE LOWER(u.role) = 'farmer' " + userDemoClause
        );

        Long farmsRecorded = jdbcTemplate.queryForObject(
                "SELECT COUNT(DISTINCT fm.farmer_id) FROM farms fm " +
                "INNER JOIN farmers f ON fm.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE LOWER(u.role) = 'farmer' " + userDemoClause, Long.class);

        Map<String, Object> growingAgg = jdbcTemplate.queryForMap(
                "SELECT " +
                "COUNT(DISTINCT c.farmer_id) AS farmers_growing, " +
                "COUNT(*) AS crop_records, " +
                "COALESCE(SUM(CASE WHEN UPPER(COALESCE(c.area_unit, 'ACRE')) LIKE '%HEC%' THEN COALESCE(c.cultivated_area, 0) ELSE COALESCE(c.cultivated_area, 0) * 0.4046856 END), 0) AS total_ha " +
                "FROM farmer_current_crops c " +
                "INNER JOIN farmers f ON c.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE c.archived_to_previous = FALSE " +
                "AND UPPER(COALESCE(c.crop_status, 'PLANNED')) IN ('SOWN', 'GROWING', 'FLOWERING', 'FRUITING', 'HARVESTING') " +
                userDemoClause
        );

        Map<String, Object> claimAgg = jdbcTemplate.queryForMap(
                "SELECT " +
                "COUNT(*) AS total_claims, " +
                "COALESCE(SUM(CASE WHEN UPPER(COALESCE(cl.status, 'SUBMITTED')) IN ('SUBMITTED', 'UNDER_REVIEW', 'ADDITIONAL_INFO_REQUIRED') THEN 1 ELSE 0 END), 0) AS pending_claims " +
                "FROM crop_loss_applications cl " +
                "INNER JOIN farmers f ON cl.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE 1=1 " + userDemoClause
        );

        Long recCount = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM crop_loss_scheme_recommendations rec " +
                "INNER JOIN crop_loss_applications cl ON rec.application_id = cl.id " +
                "INNER JOIN farmers f ON cl.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE 1=1 " + userDemoClause, Long.class);

        // New registrations 7d & 30d + monthly trend (read only timestamps)
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime cut7 = now.minusDays(7);
        LocalDateTime cut30 = now.minusDays(30);
        List<Map<String, Object>> regRows = jdbcTemplate.queryForList(
                "SELECT COALESCE(u.created_at, f.created_at) AS reg_dt " +
                "FROM farmers f INNER JOIN users u ON f.user_id = u.id WHERE LOWER(u.role) = 'farmer' " + userDemoClause
        );
        long new7 = 0L;
        long new30 = 0L;
        Map<YearMonth, Long> monthlyReg = new TreeMap<>();
        for (Map<String, Object> row : regRows) {
            LocalDateTime dt = toLocalDateTime(row.get("reg_dt"));
            if (dt != null) {
                if (!dt.isBefore(cut7)) new7++;
                if (!dt.isBefore(cut30)) new30++;
                YearMonth ym = YearMonth.from(dt);
                monthlyReg.put(ym, monthlyReg.getOrDefault(ym, 0L) + 1L);
            }
        }

        // District-wise farmer distribution
        List<Map<String, Object>> districtDist = jdbcTemplate.queryForList(
                "SELECT COALESCE(NULLIF(TRIM(f.district), ''), 'Unspecified') AS name, COUNT(*) AS count " +
                "FROM farmers f INNER JOIN users u ON f.user_id = u.id WHERE LOWER(u.role) = 'farmer' " + userDemoClause +
                " GROUP BY COALESCE(NULLIF(TRIM(f.district), ''), 'Unspecified') ORDER BY count DESC LIMIT 15"
        );

        // Crop-wise active cultivation stats (distinct farmers + total Ha + record count)
        List<Map<String, Object>> cropCultStats = jdbcTemplate.queryForList(
                "SELECT c.crop_name AS name, COUNT(DISTINCT c.farmer_id) AS farmersCount, COUNT(*) AS recordCount, " +
                "ROUND(COALESCE(SUM(CASE WHEN UPPER(COALESCE(c.area_unit, 'ACRE')) LIKE '%HEC%' THEN COALESCE(c.cultivated_area, 0) ELSE COALESCE(c.cultivated_area, 0) * 0.4046856 END), 0), 2) AS totalAreaHa " +
                "FROM farmer_current_crops c INNER JOIN farmers f ON c.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE c.archived_to_previous = FALSE " +
                "AND UPPER(COALESCE(c.crop_status, 'PLANNED')) IN ('SOWN', 'GROWING', 'FLOWERING', 'FRUITING', 'HARVESTING') " +
                userDemoClause +
                " GROUP BY c.crop_name ORDER BY farmersCount DESC, totalAreaHa DESC LIMIT 15"
        );

        // All non-archived current crops distribution (including stages)
        List<Map<String, Object>> currentCropDist = jdbcTemplate.queryForList(
                "SELECT c.crop_name AS name, COUNT(*) AS count, COUNT(DISTINCT c.farmer_id) AS farmersCount " +
                "FROM farmer_current_crops c INNER JOIN farmers f ON c.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE c.archived_to_previous = FALSE " + userDemoClause +
                " GROUP BY c.crop_name ORDER BY count DESC LIMIT 15"
        );

        // Previous crop distribution
        List<Map<String, Object>> prevCropDist = jdbcTemplate.queryForList(
                "SELECT p.crop_name AS name, COUNT(*) AS count, COUNT(DISTINCT p.farmer_id) AS farmersCount " +
                "FROM farmer_previous_crops p INNER JOIN farmers f ON p.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE 1=1 " + userDemoClause +
                " GROUP BY p.crop_name ORDER BY count DESC LIMIT 15"
        );

        // Crop-loss application status breakdown
        List<Map<String, Object>> lossByStatus = jdbcTemplate.queryForList(
                "SELECT UPPER(COALESCE(cl.status, 'SUBMITTED')) AS name, COUNT(*) AS count " +
                "FROM crop_loss_applications cl INNER JOIN farmers f ON cl.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE 1=1 " + userDemoClause +
                " GROUP BY UPPER(COALESCE(cl.status, 'SUBMITTED')) ORDER BY count DESC"
        );

        // Government scheme recommendation statistics
        List<Map<String, Object>> schemeRecStats = jdbcTemplate.queryForList(
                "SELECT rec.scheme_title AS name, COUNT(*) AS count " +
                "FROM crop_loss_scheme_recommendations rec " +
                "INNER JOIN crop_loss_applications cl ON rec.application_id = cl.id " +
                "INNER JOIN farmers f ON cl.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE 1=1 " + userDemoClause +
                " GROUP BY rec.scheme_title ORDER BY count DESC LIMIT 10"
        );

        // Recent registrations (top 8 without loading full table)
        List<Map<String, Object>> recentRows = jdbcTemplate.queryForList(
                "SELECT f.id AS farmerId, u.full_name AS fullName, u.username AS username, f.district AS district, " +
                "f.state AS state, COALESCE(u.active, TRUE) AS active, " +
                "(COALESCE(u.is_demo, FALSE) OR COALESCE(f.is_demo, FALSE)) AS isDemo, " +
                "COALESCE(u.created_at, f.created_at) AS createdAt, " +
                "(SELECT MAX(fm.current_crops) FROM farms fm WHERE fm.farmer_id = f.id) AS currentCrops " +
                "FROM farmers f INNER JOIN users u ON f.user_id = u.id WHERE LOWER(u.role) = 'farmer' " + userDemoClause +
                " ORDER BY COALESCE(u.created_at, f.created_at) DESC, f.id DESC LIMIT 8"
        );

        double totalHa = round2(asDouble(growingAgg.get("total_ha")));
        double totalAcres = round2(totalHa * HA_TO_ACRE);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("accountScope", scope);
        out.put("totalFarmers", asLong(farmerCounts.get("total_farmers")));
        out.put("activeFarmers", asLong(farmerCounts.get("active_farmers")));
        out.put("inactiveFarmers", asLong(farmerCounts.get("inactive_farmers")));
        out.put("demoFarmersCount", asLong(farmerCounts.get("demo_farmers")));
        out.put("genuineFarmersCount", asLong(farmerCounts.get("genuine_farmers")));
        out.put("farmsRecorded", farmsRecorded != null ? farmsRecorded : 0L);
        out.put("farmersCurrentlyGrowingCrops", asLong(growingAgg.get("farmers_growing")));
        out.put("totalCurrentCropRecords", asLong(growingAgg.get("crop_records")));
        out.put("totalCultivatedAreaHectares", totalHa);
        out.put("totalCultivatedAreaAcres", totalAcres);
        out.put("totalCropLossApplications", asLong(claimAgg.get("total_claims")));
        out.put("pendingCropLossApplications", asLong(claimAgg.get("pending_claims")));
        out.put("totalSchemeRecommendationsSent", recCount != null ? recCount : 0L);
        out.put("newRegistrationsLast7Days", new7);
        out.put("newRegistrationsLast30Days", new30);

        out.put("districtDistribution", districtDist);
        out.put("cropCultivationStats", cropCultStats);
        out.put("currentCropDistribution", currentCropDist);
        out.put("previousCropDistribution", prevCropDist);
        out.put("cropLossByStatus", lossByStatus);
        out.put("schemeRecommendationsByScheme", schemeRecStats);
        out.put("registrationTrend", monthlyReg.entrySet().stream()
                .map(e -> kv("period", e.getKey().toString(), "count", e.getValue()))
                .collect(Collectors.toList()));
        out.put("recentRegistrations", recentRows);
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminCropStatistics(
            String cropRaw,
            String districtRaw,
            String seasonRaw,
            Integer year,
            String cropStatusRaw,
            String accountScopeRaw) {

        String scope = normalizeScope(accountScopeRaw, "ALL");
        String userDemoClause = scopeClauseOnUsersAndFarmers(scope, "u", "f");
        String stdCrop = hasText(cropRaw) && !"ALL".equalsIgnoreCase(cropRaw.trim())
                ? CropTaxonomyCatalog.standardizeCropName(cropRaw.trim()) : "";
        String distFilter = hasText(districtRaw) && !"ALL".equalsIgnoreCase(districtRaw.trim()) ? districtRaw.trim() : "";
        String seasonFilter = hasText(seasonRaw) && !"ALL".equalsIgnoreCase(seasonRaw.trim()) ? seasonRaw.trim() : "";
        String statusFilter = hasText(cropStatusRaw) && !"ALL".equalsIgnoreCase(cropStatusRaw.trim())
                ? cropStatusRaw.trim().toUpperCase(Locale.ROOT) : "ACTIVE_GROWING";

        StringBuilder sql = new StringBuilder(
                "SELECT c.id, c.farmer_id, c.crop_name, COALESCE(NULLIF(TRIM(c.district), ''), COALESCE(f.district, 'Unspecified')) AS eff_dist, " +
                "COALESCE(c.season, 'Rabi') AS season, UPPER(COALESCE(c.crop_status, 'PLANNED')) AS crop_status, " +
                "UPPER(COALESCE(c.growth_stage, 'PLANNED')) AS growth_stage, c.cultivated_area, c.area_unit, " +
                "c.sowing_date, c.expected_harvest_date, (COALESCE(c.is_demo, FALSE) OR COALESCE(f.is_demo, FALSE) OR COALESCE(u.is_demo, FALSE)) AS is_demo " +
                "FROM farmer_current_crops c INNER JOIN farmers f ON c.farmer_id = f.id INNER JOIN users u ON f.user_id = u.id " +
                "WHERE c.archived_to_previous = FALSE AND (u.active IS NULL OR u.active = TRUE) " + userDemoClause
        );
        List<Object> params = new ArrayList<>();
        if (!stdCrop.isEmpty()) {
            sql.append(" AND LOWER(c.crop_name) = LOWER(?)");
            params.add(stdCrop);
        }
        if (!distFilter.isEmpty()) {
            sql.append(" AND LOWER(COALESCE(NULLIF(TRIM(c.district), ''), f.district)) = LOWER(?)");
            params.add(distFilter);
        }
        if (!seasonFilter.isEmpty()) {
            sql.append(" AND LOWER(COALESCE(c.season, '')) = LOWER(?)");
            params.add(seasonFilter);
        }
        if (year != null) {
            sql.append(" AND ((c.sowing_date IS NOT NULL AND YEAR(c.sowing_date) = ?) OR (c.expected_harvest_date IS NOT NULL AND YEAR(c.expected_harvest_date) = ?))");
            params.add(year);
            params.add(year);
        }
        if ("ACTIVE_GROWING".equals(statusFilter)) {
            sql.append(" AND UPPER(COALESCE(c.crop_status, 'PLANNED')) IN ('SOWN', 'GROWING', 'FLOWERING', 'FRUITING', 'HARVESTING')");
        } else if (!"ANY_STATUS".equals(statusFilter)) {
            sql.append(" AND UPPER(COALESCE(c.crop_status, 'PLANNED')) = ?");
            params.add(statusFilter);
        }

        List<Map<String, Object>> rows = jdbcTemplate.queryForList(sql.toString(), params.toArray());

        Set<Long> distinctFarmers = new LinkedHashSet<>();
        double totalHa = 0.0;
        double estHarvestTonnes = 0.0;
        boolean hasReliableYield = false;
        Map<String, Set<Long>> farmersByCrop = new LinkedHashMap<>();
        Map<String, Double> areaByCropHa = new LinkedHashMap<>();
        Map<String, Set<Long>> farmersByDistrict = new LinkedHashMap<>();
        Map<String, Double> areaByDistrictHa = new LinkedHashMap<>();
        Map<String, Double> estByDistrictT = new LinkedHashMap<>();
        Map<String, Integer> stageCounts = new LinkedHashMap<>();
        Map<YearMonth, Set<Long>> farmersByHarvestMonth = new TreeMap<>();
        Map<YearMonth, Double> areaByHarvestMonthHa = new TreeMap<>();
        Map<YearMonth, Double> estByHarvestMonthT = new TreeMap<>();

        // Cache state DES yield per crop briefly
        Map<String, Double> yieldTonnesPerHaByCrop = new HashMap<>();

        for (Map<String, Object> r : rows) {
            Long fId = asLong(r.get("farmer_id"));
            String cName = CropTaxonomyCatalog.standardizeCropName(String.valueOf(r.get("crop_name")));
            String dist = String.valueOf(r.get("eff_dist"));
            String stage = String.valueOf(r.get("growth_stage"));
            double rawArea = asDouble(r.get("cultivated_area"));
            String unit = r.get("area_unit") != null ? String.valueOf(r.get("area_unit")) : "ACRE";
            double ha = unit.toUpperCase(Locale.ROOT).contains("HEC") ? rawArea : (rawArea * ACRE_TO_HA);

            distinctFarmers.add(fId);
            totalHa += ha;

            farmersByCrop.computeIfAbsent(cName, k -> new LinkedHashSet<>()).add(fId);
            areaByCropHa.put(cName, areaByCropHa.getOrDefault(cName, 0.0) + ha);

            farmersByDistrict.computeIfAbsent(dist, k -> new LinkedHashSet<>()).add(fId);
            areaByDistrictHa.put(dist, areaByDistrictHa.getOrDefault(dist, 0.0) + ha);

            stageCounts.put(stage, stageCounts.getOrDefault(stage, 0) + 1);

            double yPerHa = yieldTonnesPerHaByCrop.computeIfAbsent(cName, k -> resolveReliableYieldTonnesPerHa(k));
            double plotEstT = yPerHa > 0 ? ha * yPerHa : 0.0;
            if (yPerHa > 0) hasReliableYield = true;
            estHarvestTonnes += plotEstT;
            estByDistrictT.put(dist, estByDistrictT.getOrDefault(dist, 0.0) + plotEstT);

            LocalDate harvDate = toLocalDate(r.get("expected_harvest_date"));
            if (harvDate == null) {
                LocalDate sowDate = toLocalDate(r.get("sowing_date"));
                if (sowDate != null) {
                    harvDate = sowDate.plusDays(AgronomicCatalog.getProfile(cName).durationDays);
                }
            }
            if (harvDate != null) {
                YearMonth ym = YearMonth.from(harvDate);
                farmersByHarvestMonth.computeIfAbsent(ym, k -> new LinkedHashSet<>()).add(fId);
                areaByHarvestMonthHa.put(ym, areaByHarvestMonthHa.getOrDefault(ym, 0.0) + ha);
                estByHarvestMonthT.put(ym, estByHarvestMonthT.getOrDefault(ym, 0.0) + plotEstT);
            }
        }

        List<Map<String, Object>> cropWiseList = farmersByCrop.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("cropName", e.getKey());
                    m.put("distinctFarmers", e.getValue().size());
                    double aHa = round2(areaByCropHa.getOrDefault(e.getKey(), 0.0));
                    m.put("totalAreaHa", aHa);
                    m.put("totalAreaAcres", round2(aHa * HA_TO_ACRE));
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> districtWiseList = farmersByDistrict.entrySet().stream()
                .sorted((a, b) -> Integer.compare(b.getValue().size(), a.getValue().size()))
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("district", e.getKey());
                    m.put("distinctFarmers", e.getValue().size());
                    double aHa = round2(areaByDistrictHa.getOrDefault(e.getKey(), 0.0));
                    m.put("totalAreaHa", aHa);
                    m.put("totalAreaAcres", round2(aHa * HA_TO_ACRE));
                    m.put("estimatedHarvestTonnes", round2(estByDistrictT.getOrDefault(e.getKey(), 0.0)));
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> harvestMonthList = farmersByHarvestMonth.entrySet().stream()
                .map(e -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("monthKey", e.getKey().toString());
                    m.put("monthLabel", e.getKey().atDay(1).format(MONTH_FMT));
                    m.put("distinctFarmers", e.getValue().size());
                    m.put("totalAreaHa", round2(areaByHarvestMonthHa.getOrDefault(e.getKey(), 0.0)));
                    m.put("estimatedHarvestTonnes", round2(estByHarvestMonthT.getOrDefault(e.getKey(), 0.0)));
                    return m;
                }).collect(Collectors.toList());

        List<Map<String, Object>> growthStageList = stageCounts.entrySet().stream()
                .map(e -> kv("stage", e.getKey(), "count", e.getValue()))
                .collect(Collectors.toList());

        // DES Historical Production comparison (strictly labeled as DES historical actuals)
        List<Map<String, Object>> desHistorical = Collections.emptyList();
        if (!stdCrop.isEmpty() && !distFilter.isEmpty()) {
            List<HistoricalCropProduction> desRows = historicalCropProductionRepository.findByDistrictAndCropOrderByYearDesc(distFilter, stdCrop);
            desHistorical = desRows.stream()
                    .sorted(Comparator.comparingInt(p -> p.getYearStart() != null ? p.getYearStart() : 0))
                    .map(p -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("year", p.getAgriculturalYear());
                        m.put("season", p.getSeason());
                        m.put("productionTonnes", p.getProductionQuantity());
                        m.put("areaHa", p.getCultivatedArea());
                        m.put("yieldKgPerHa", p.getYieldPerHectare());
                        m.put("source", p.getSource());
                        return m;
                    }).collect(Collectors.toList());
        } else if (!stdCrop.isEmpty()) {
            desHistorical = jdbcTemplate.query(
                    "SELECT p.agricultural_year, ROUND(SUM(COALESCE(p.production_quantity, 0)), 1), " +
                    "ROUND(SUM(COALESCE(p.cultivated_area, 0)), 1) " +
                    "FROM historical_crop_production p INNER JOIN crop_master cm ON p.crop_id = cm.crop_id " +
                    "WHERE LOWER(cm.standardized_name) = LOWER(?) GROUP BY p.agricultural_year ORDER BY p.agricultural_year ASC",
                    new Object[]{stdCrop},
                    (rs, rowNum) -> {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("year", rs.getString(1));
                        m.put("productionTonnes", rs.getDouble(2));
                        m.put("areaHa", rs.getDouble(3));
                        return m;
                    }
            );
        }

        List<String> availCrops = jdbcTemplate.queryForList(
                "SELECT DISTINCT standardized_name FROM crop_master ORDER BY standardized_name", String.class);
        List<String> availDists = farmerRepository.findDistinctDistricts();

        String expectedWindowText = harvestMonthList.isEmpty()
                ? "Insufficient sowing/harvest dates"
                : (harvestMonthList.get(0).get("monthLabel") + (harvestMonthList.size() > 1 ? (" to " + harvestMonthList.get(harvestMonthList.size() - 1).get("monthLabel")) : ""));

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("accountScope", scope);
        out.put("selectedCrop", stdCrop.isEmpty() ? "ALL" : stdCrop);
        out.put("selectedDistrict", distFilter.isEmpty() ? "ALL" : distFilter);
        out.put("selectedSeason", seasonFilter.isEmpty() ? "ALL" : seasonFilter);
        out.put("selectedStatus", statusFilter);
        out.put("distinctFarmersGrowing", distinctFarmers.size());
        out.put("activePlotsCount", rows.size());
        out.put("totalAreaHectares", round2(totalHa));
        out.put("totalAreaAcres", round2(totalHa * HA_TO_ACRE));
        out.put("estimatedHarvestAvailable", hasReliableYield && totalHa > 0);
        out.put("estimatedHarvestTonnes", hasReliableYield ? round2(estHarvestTonnes) : null);
        out.put("estimatedNote", "Estimated future harvest computed from DES historical / ICAR yield benchmarks and farmer-reported area — NOT measured actual harvest.");
        out.put("expectedHarvestPeriod", expectedWindowText);
        out.put("cropWiseFarmerCount", cropWiseList);
        out.put("districtWiseCultivation", districtWiseList);
        out.put("expectedHarvestByMonth", harvestMonthList);
        out.put("growthStageDistribution", growthStageList);
        out.put("historicalProductionComparison", desHistorical);
        out.put("availableCrops", availCrops);
        out.put("availableDistricts", availDists);
        return out;
    }

    @Transactional(readOnly = true)
    public Map<String, Object> getAdminSupplyChainOverview(String cropRaw, String districtRaw, String accountScopeRaw) {
        String stdCrop = CropTaxonomyCatalog.standardizeCropName(hasText(cropRaw) ? cropRaw.trim() : "Onion");
        String dist = hasText(districtRaw) && !"ALL".equalsIgnoreCase(districtRaw.trim()) ? districtRaw.trim() : "Pune";
        String scope = normalizeScope(accountScopeRaw, "GENUINE");

        // Reuse existing MarketService analysis (zero calculation duplication!)
        MarketAnalysisDto marketDto = marketService.analyzeCropMarket(stdCrop, "Maharashtra", dist, null, null, null, null, 5);
        // Reuse our SQL-aggregated crop stats (without mixing DEMO into GENUINE by default!)
        Map<String, Object> cropStats = getAdminCropStatistics(stdCrop, "ALL", "ALL", null, "ACTIVE_GROWING", scope);

        // Extract historical production rows cleanly
        List<HistoricalCropProduction> desRows = historicalCropProductionRepository.findByDistrictAndCropOrderByYearDesc(dist, stdCrop);
        List<Map<String, Object>> desSeries = desRows.stream()
                .sorted(Comparator.comparingInt(p -> p.getYearStart() != null ? p.getYearStart() : 0))
                .map(p -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("year", p.getAgriculturalYear());
                    m.put("season", p.getSeason());
                    m.put("productionTonnes", p.getProductionQuantity());
                    m.put("areaHa", p.getCultivatedArea());
                    m.put("yieldKgPerHa", p.getYieldPerHectare());
                    return m;
                }).collect(Collectors.toList());

        // Price-derived demand trend from MarketAnalysisDto historical + forecast
        List<Map<String, Object>> demandTrend = new ArrayList<>();
        if (marketDto != null && marketDto.getHistoricalSeries() != null && !marketDto.getHistoricalSeries().isEmpty()) {
            List<MarketAnalysisDto.PricePointDto> hist = marketDto.getHistoricalSeries();
            List<MarketAnalysisDto.PricePointDto> slice = hist.subList(Math.max(0, hist.size() - 24), hist.size());
            double mean = slice.stream().filter(p -> p.getModalPrice() != null && p.getModalPrice() > 0)
                    .mapToDouble(MarketAnalysisDto.PricePointDto::getModalPrice).average().orElse(1.0);
            for (MarketAnalysisDto.PricePointDto p : slice) {
                if (p.getDate() != null && p.getModalPrice() != null) {
                    Map<String, Object> pt = new LinkedHashMap<>();
                    pt.put("date", p.getDate().toString());
                    pt.put("demandIndex", round2((p.getModalPrice() / mean) * 100.0));
                    pt.put("modalPrice", p.getModalPrice());
                    demandTrend.add(pt);
                }
            }
        }

        // Genuine arrival series if available in MarketAnalysisDto
        List<Map<String, Object>> arrivalSeries = new ArrayList<>();
        if (marketDto != null && Boolean.TRUE.equals(marketDto.getArrivalsAvailable()) && marketDto.getHistoricalSeries() != null) {
            for (MarketAnalysisDto.PricePointDto p : marketDto.getHistoricalSeries()) {
                if (p.getDate() != null && p.getArrivalQuintals() != null) {
                    Map<String, Object> pt = new LinkedHashMap<>();
                    pt.put("date", p.getDate().toString());
                    pt.put("arrivalQuintals", p.getArrivalQuintals());
                    arrivalSeries.add(pt);
                }
            }
        }

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("crop", stdCrop);
        out.put("district", dist);
        out.put("accountScope", scope);
        out.put("farmerCultivation", cropStats);
        out.put("marketAnalysis", marketDto);
        out.put("desProductionSeries", desSeries);
        out.put("demandSignalSeries", demandTrend);
        out.put("mandiArrivalSeries", arrivalSeries);
        out.put("demandSignalDisclaimer", "Estimated price-derived demand signal computed from modal price movement; rising prices alone do not prove buyer demand increased (supply shocks can also raise prices).");
        return out;
    }

    private double resolveReliableYieldTonnesPerHa(String stdCrop) {
        List<Object[]> rows = historicalCropProductionRepository.summarizeYieldByDistrictAndSeason(stdCrop);
        boolean isCotton = "Cotton".equalsIgnoreCase(stdCrop);
        double weighted = 0.0;
        long totalCnt = 0L;
        for (Object[] r : rows) {
            double rawAvg = r[2] instanceof Number ? ((Number) r[2]).doubleValue() : 0.0;
            long cnt = r[3] instanceof Number ? ((Number) r[3]).longValue() : 1L;
            if (rawAvg <= 0) continue;
            double tHa = isCotton ? (rawAvg * 170.0) / 1000.0 : (rawAvg / 1000.0);
            if (tHa > 0 && tHa <= 250.0) {
                weighted += tHa * cnt;
                totalCnt += cnt;
            }
        }
        if (totalCnt > 0) return round2(weighted / totalCnt);
        if (AgronomicCatalog.hasExactProfile(stdCrop)) {
            AgronomicCatalog.CropAgronomicProfile prof = AgronomicCatalog.getProfile(stdCrop);
            return round2((((prof.minYieldQPerAcre + prof.maxYieldQPerAcre) / 2.0) * HA_TO_ACRE) / 10.0);
        }
        return 0.0;
    }

    private String normalizeScope(String raw, String def) {
        if (!hasText(raw)) return def;
        String s = raw.trim().toUpperCase(Locale.ROOT);
        if ("GENUINE".equals(s) || "DEMO".equals(s) || "ALL".equals(s)) return s;
        return def;
    }

    private String scopeClauseOnUsersAndFarmers(String scope, String uAlias, String fAlias) {
        if ("GENUINE".equals(scope)) {
            return " AND COALESCE(" + uAlias + ".is_demo, FALSE) = FALSE AND COALESCE(" + fAlias + ".is_demo, FALSE) = FALSE ";
        }
        if ("DEMO".equals(scope)) {
            return " AND (COALESCE(" + uAlias + ".is_demo, FALSE) = TRUE OR COALESCE(" + fAlias + ".is_demo, FALSE) = TRUE) ";
        }
        return "";
    }

    private LocalDateTime toLocalDateTime(Object val) {
        if (val instanceof LocalDateTime) return (LocalDateTime) val;
        if (val instanceof Timestamp) return ((Timestamp) val).toLocalDateTime();
        return null;
    }

    private LocalDate toLocalDate(Object val) {
        if (val instanceof LocalDate) return (LocalDate) val;
        if (val instanceof Date) return ((Date) val).toLocalDate();
        if (val instanceof Timestamp) return ((Timestamp) val).toLocalDateTime().toLocalDate();
        return null;
    }

    private long asLong(Object val) {
        return val instanceof Number ? ((Number) val).longValue() : 0L;
    }

    private double asDouble(Object val) {
        return val instanceof Number ? ((Number) val).doubleValue() : 0.0;
    }

    private Map<String, Object> kv(String k1, Object v1, String k2, Object v2) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(k1, v1);
        m.put(k2, v2);
        return m;
    }

    private boolean hasText(String s) { return s != null && !s.trim().isEmpty(); }
    private double round2(double v) { return Math.round(v * 100.0) / 100.0; }
}
