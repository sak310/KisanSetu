package com.kisansetu.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import javax.annotation.PostConstruct;
import java.util.*;

/**
 * HTTP Client for the KisanSetu Python FastAPI ML Service (scikit-learn + XGBoost).
 * Gracefully degrades if the Python service is stopped or disabled so Spring Boot
 * continues operating safely with statistical fallbacks.
 */
@Service
public class PythonMlClientService {

    private static final Logger log = LoggerFactory.getLogger(PythonMlClientService.class);

    @Value("${kisansetu.ml.service-url:http://localhost:5000/api/v1}")
    private String serviceUrl;

    @Value("${kisansetu.ml.enabled:true}")
    private boolean enabled;

    @Value("${kisansetu.ml.timeout-ms:8000}")
    private int timeoutMs;

    private RestTemplate restTemplate;
    private volatile long unreachableUntilMs = 0L;

    @PostConstruct
    public void init() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.min(1000, timeoutMs));
        factory.setReadTimeout(timeoutMs);
        this.restTemplate = new RestTemplate(factory);
    }

    public boolean isMlEnabled() {
        return enabled;
    }

    private boolean isCircuitOpen() {
        return System.currentTimeMillis() < unreachableUntilMs;
    }

    private void markReachable() {
        unreachableUntilMs = 0L;
    }

    private void markUnreachable() {
        unreachableUntilMs = System.currentTimeMillis() + 20000L;
    }

    public Map<String, Object> getHealth() {
        if (!enabled) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "DISABLED");
            return out;
        }
        try {
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/health",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            markReachable();
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            markUnreachable();
            log.debug("Python ML health check unreachable: {}", e.getMessage());
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "UNREACHABLE");
            out.put("error", e.getMessage());
            return out;
        }
    }

    public Map<String, Object> getModelsSummary() {
        if (!enabled || isCircuitOpen()) return Collections.emptyMap();
        try {
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/models/summary",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            markReachable();
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            markUnreachable();
            log.debug("Python ML models summary unavailable: {}", e.getMessage());
            return Collections.emptyMap();
        }
    }

    public Map<String, Object> triggerTraining(boolean refreshWeather) {
        if (!enabled) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("accepted", false);
            out.put("message", "ML service is disabled in configuration.");
            return out;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("refreshWeather", refreshWeather);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            HttpEntity<Map<String, Object>> entity = new HttpEntity<>(payload, headers);
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/train",
                    HttpMethod.POST,
                    entity,
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            log.warn("Failed to trigger Python ML training: {}", e.getMessage());
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("accepted", false);
            out.put("message", "Python ML service unreachable: " + e.getMessage());
            return out;
        }
    }

    public Map<String, Object> getTrainingStatus() {
        if (!enabled) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "DISABLED");
            return out;
        }
        try {
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/train/status",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            log.debug("Failed to read Python ML training status: {}", e.getMessage());
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("status", "UNREACHABLE");
            out.put("error", e.getMessage());
            return out;
        }
    }

    public Map<String, Object> predictPrice(
            String crop,
            String district,
            String mandi,
            int forecastMonths,
            List<Map<String, Object>> recentPrices,
            Double liveTempC,
            Integer liveHumidityPct,
            Double livePrecipMm,
            Double desHistYieldKgHa,
            Double desHistAreaHa,
            Double confirmedFarmerPlanAcres) {
        if (!enabled || isCircuitOpen() || recentPrices == null || recentPrices.size() < 5) {
            return Collections.emptyMap();
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("crop", crop);
            payload.put("district", district != null && !district.trim().isEmpty() ? district : "Pune");
            payload.put("mandi", mandi != null ? mandi : "");
            payload.put("forecastMonths", Math.max(1, Math.min(6, forecastMonths)));
            payload.put("recentPrices", recentPrices);
            if (liveTempC != null) payload.put("liveTempC", liveTempC);
            if (liveHumidityPct != null) payload.put("liveHumidityPct", liveHumidityPct.doubleValue());
            if (livePrecipMm != null) payload.put("livePrecipMm", livePrecipMm);
            if (desHistYieldKgHa != null) payload.put("desHistYieldKgHa", desHistYieldKgHa);
            if (desHistAreaHa != null) payload.put("desHistAreaHa", desHistAreaHa);
            payload.put("confirmedFarmerPlanAcres", confirmedFarmerPlanAcres != null ? confirmedFarmerPlanAcres : 0.0);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/predict/price",
                    HttpMethod.POST,
                    new HttpEntity<>(payload, headers),
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            markReachable();
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            markUnreachable();
            log.debug("ML predictPrice fallback for {} ({}): {}", crop, district, e.getMessage());
            return Collections.emptyMap();
        }
    }

    public Map<String, Object> predictSupply(
            String crop,
            String district,
            String season,
            Double desCultivatedAreaHa,
            Double prevYearYieldKgHa,
            Double prev3YrAvgYieldKgHa,
            Double prevYearAreaHa,
            Double confirmedFarmerPlanAcres,
            Double rain30dMm,
            Double tempMeanC,
            Double tempMaxC,
            Integer drySpellDays30d) {
        if (!enabled || isCircuitOpen()) {
            return Collections.emptyMap();
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("crop", crop);
            payload.put("district", district != null && !district.trim().isEmpty() ? district : "Pune");
            payload.put("season", season != null && !season.trim().isEmpty() ? season : "Rabi");
            if (desCultivatedAreaHa != null) payload.put("desCultivatedAreaHa", desCultivatedAreaHa);
            if (prevYearYieldKgHa != null) payload.put("prevYearYieldKgHa", prevYearYieldKgHa);
            if (prev3YrAvgYieldKgHa != null) payload.put("prev3YrAvgYieldKgHa", prev3YrAvgYieldKgHa);
            if (prevYearAreaHa != null) payload.put("prevYearAreaHa", prevYearAreaHa);
            payload.put("confirmedFarmerPlanAcres", confirmedFarmerPlanAcres != null ? confirmedFarmerPlanAcres : 0.0);
            if (rain30dMm != null) payload.put("rain30dMm", rain30dMm);
            if (tempMeanC != null) payload.put("tempMeanC", tempMeanC);
            if (tempMaxC != null) payload.put("tempMaxC", tempMaxC);
            if (drySpellDays30d != null) payload.put("drySpellDays30d", drySpellDays30d);

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/predict/supply",
                    HttpMethod.POST,
                    new HttpEntity<>(payload, headers),
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            markReachable();
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            markUnreachable();
            log.debug("ML predictSupply fallback for {} ({}): {}", crop, district, e.getMessage());
            return Collections.emptyMap();
        }
    }

    public Map<String, Object> predictPlantDisease(byte[] imageBytes, String filename, String selectedCrop) {
        if (!enabled || imageBytes == null || imageBytes.length == 0) {
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("available", false);
            out.put("reason", "ML service disabled or empty image.");
            return out;
        }
        try {
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("imageBase64", Base64.getEncoder().encodeToString(imageBytes));
            payload.put("filename", filename != null ? filename : "leaf.jpg");
            if (selectedCrop != null && !selectedCrop.trim().isEmpty()) {
                payload.put("selectedCrop", selectedCrop.trim());
            }

            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/disease/predict",
                    HttpMethod.POST,
                    new HttpEntity<>(payload, headers),
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            log.warn("ML predictPlantDisease unreachable: {}", e.getMessage());
            Map<String, Object> out = new LinkedHashMap<>();
            out.put("available", false);
            out.put("serviceDown", true);
            out.put("reason", "Plant disease ML service is currently unreachable (" + e.getMessage() + ").");
            return out;
        }
    }

    public Map<String, Object> getDiseaseModelMetrics() {
        if (!enabled) return Collections.emptyMap();
        try {
            ResponseEntity<Map<String, Object>> resp = restTemplate.exchange(
                    serviceUrl + "/disease/metrics",
                    HttpMethod.GET,
                    null,
                    new ParameterizedTypeReference<Map<String, Object>>() {});
            return resp.getBody() != null ? resp.getBody() : Collections.emptyMap();
        } catch (Exception e) {
            return Collections.emptyMap();
        }
    }
}
