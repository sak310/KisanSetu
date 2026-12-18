package com.kisansetu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final long CACHE_TTL_MINUTES = 60;

    private static final Map<String, double[]> DISTRICT_COORDS = new LinkedHashMap<>();
    static {
        DISTRICT_COORDS.put("ahmednagar", new double[]{19.0948, 74.7480, 560.0});
        DISTRICT_COORDS.put("akola", new double[]{20.7002, 77.0082, 810.0});
        DISTRICT_COORDS.put("amravati", new double[]{20.9320, 77.7523, 870.0});
        DISTRICT_COORDS.put("aurangabad", new double[]{19.8762, 75.3433, 730.0});
        DISTRICT_COORDS.put("beed", new double[]{18.9891, 75.7601, 680.0});
        DISTRICT_COORDS.put("bhandara", new double[]{21.1777, 79.6570, 1320.0});
        DISTRICT_COORDS.put("buldhana", new double[]{20.5292, 76.1842, 760.0});
        DISTRICT_COORDS.put("chandrapur", new double[]{19.9615, 79.2961, 1250.0});
        DISTRICT_COORDS.put("dhule", new double[]{20.9042, 74.7749, 610.0});
        DISTRICT_COORDS.put("gadchiroli", new double[]{20.1849, 80.0030, 1480.0});
        DISTRICT_COORDS.put("gondia", new double[]{21.4624, 80.2210, 1400.0});
        DISTRICT_COORDS.put("hingoli", new double[]{19.7174, 77.1494, 890.0});
        DISTRICT_COORDS.put("jalgaon", new double[]{21.0077, 75.5626, 750.0});
        DISTRICT_COORDS.put("jalna", new double[]{19.8347, 75.8816, 710.0});
        DISTRICT_COORDS.put("kolhapur", new double[]{16.7050, 74.2433, 1900.0});
        DISTRICT_COORDS.put("latur", new double[]{18.4088, 76.5604, 780.0});
        DISTRICT_COORDS.put("mumbai", new double[]{19.0760, 72.8777, 2200.0});
        DISTRICT_COORDS.put("nagpur", new double[]{21.1458, 79.0882, 1100.0});
        DISTRICT_COORDS.put("nanded", new double[]{19.1383, 77.3210, 910.0});
        DISTRICT_COORDS.put("nandurbar", new double[]{21.3700, 74.2400, 840.0});
        DISTRICT_COORDS.put("nashik", new double[]{19.9975, 73.7898, 700.0});
        DISTRICT_COORDS.put("osmanabad", new double[]{18.1861, 76.0419, 710.0});
        DISTRICT_COORDS.put("palghar", new double[]{19.6967, 72.7699, 2350.0});
        DISTRICT_COORDS.put("parbhani", new double[]{19.2608, 76.7748, 860.0});
        DISTRICT_COORDS.put("pune", new double[]{18.5204, 73.8567, 720.0});
        DISTRICT_COORDS.put("raigad", new double[]{18.5158, 73.1822, 3100.0});
        DISTRICT_COORDS.put("ratnagiri", new double[]{16.9902, 73.3120, 3200.0});
        DISTRICT_COORDS.put("sangli", new double[]{16.8524, 74.5815, 620.0});
        DISTRICT_COORDS.put("satara", new double[]{17.6805, 74.0183, 980.0});
        DISTRICT_COORDS.put("sindhudurg", new double[]{16.3492, 73.5594, 3250.0});
        DISTRICT_COORDS.put("solapur", new double[]{17.6599, 75.9064, 540.0});
        DISTRICT_COORDS.put("thane", new double[]{19.2183, 72.9781, 2400.0});
        DISTRICT_COORDS.put("wardha", new double[]{20.7453, 78.6022, 1060.0});
        DISTRICT_COORDS.put("washim", new double[]{20.1119, 77.1313, 850.0});
        DISTRICT_COORDS.put("yavatmal", new double[]{20.3899, 78.1307, 990.0});
    }

    public static class DailyForecast {
        private String date;
        private Double minTempC;
        private Double maxTempC;
        private Double precipitationMm;
        private Integer precipProbabilityPct;
        private String conditionCode;

        public String getDate() { return date; }
        public void setDate(String date) { this.date = date; }
        public Double getMinTempC() { return minTempC; }
        public void setMinTempC(Double minTempC) { this.minTempC = minTempC; }
        public Double getMaxTempC() { return maxTempC; }
        public void setMaxTempC(Double maxTempC) { this.maxTempC = maxTempC; }
        public Double getPrecipitationMm() { return precipitationMm; }
        public void setPrecipitationMm(Double precipitationMm) { this.precipitationMm = precipitationMm; }
        public Integer getPrecipProbabilityPct() { return precipProbabilityPct; }
        public void setPrecipProbabilityPct(Integer precipProbabilityPct) { this.precipProbabilityPct = precipProbabilityPct; }
        public String getConditionCode() { return conditionCode; }
        public void setConditionCode(String conditionCode) { this.conditionCode = conditionCode; }
    }

    public static class DistrictWeather {
        private String district;
        private boolean liveAvailable;
        private boolean cached;
        private Double temperatureC;
        private Double minTempC;
        private Double maxTempC;
        private Integer humidityPct;
        private Double windKmh;
        private Double precipitationMm;
        private Integer precipitationProbabilityPct;
        private Double annualRainfallBaselineMm;
        private String climateZone;
        private String conditionCode; // SUNNY | PARTLY_CLOUDY | FOGGY | RAINY | STORM | UNAVAILABLE
        private String errorMessage;
        private LocalDateTime fetchedAt;
        private List<DailyForecast> forecast = new ArrayList<>();

        public String getDistrict() { return district; }
        public void setDistrict(String district) { this.district = district; }
        public boolean isLiveAvailable() { return liveAvailable; }
        public void setLiveAvailable(boolean liveAvailable) { this.liveAvailable = liveAvailable; }
        public boolean isCached() { return cached; }
        public void setCached(boolean cached) { this.cached = cached; }
        public Double getTemperatureC() { return temperatureC; }
        public void setTemperatureC(Double temperatureC) { this.temperatureC = temperatureC; }
        public Double getMinTempC() { return minTempC; }
        public void setMinTempC(Double minTempC) { this.minTempC = minTempC; }
        public Double getMaxTempC() { return maxTempC; }
        public void setMaxTempC(Double maxTempC) { this.maxTempC = maxTempC; }
        public Integer getHumidityPct() { return humidityPct; }
        public void setHumidityPct(Integer humidityPct) { this.humidityPct = humidityPct; }
        public Double getWindKmh() { return windKmh; }
        public void setWindKmh(Double windKmh) { this.windKmh = windKmh; }
        public Double getPrecipitationMm() { return precipitationMm; }
        public void setPrecipitationMm(Double precipitationMm) { this.precipitationMm = precipitationMm; }
        public Integer getPrecipitationProbabilityPct() { return precipitationProbabilityPct; }
        public void setPrecipitationProbabilityPct(Integer precipitationProbabilityPct) { this.precipitationProbabilityPct = precipitationProbabilityPct; }
        public Double getAnnualRainfallBaselineMm() { return annualRainfallBaselineMm; }
        public void setAnnualRainfallBaselineMm(Double annualRainfallBaselineMm) { this.annualRainfallBaselineMm = annualRainfallBaselineMm; }
        public String getClimateZone() { return climateZone; }
        public void setClimateZone(String climateZone) { this.climateZone = climateZone; }
        public String getConditionCode() { return conditionCode; }
        public void setConditionCode(String conditionCode) { this.conditionCode = conditionCode; }
        public String getErrorMessage() { return errorMessage; }
        public void setErrorMessage(String errorMessage) { this.errorMessage = errorMessage; }
        public LocalDateTime getFetchedAt() { return fetchedAt; }
        public void setFetchedAt(LocalDateTime fetchedAt) { this.fetchedAt = fetchedAt; }
        public List<DailyForecast> getForecast() { return forecast; }
        public void setForecast(List<DailyForecast> forecast) { this.forecast = forecast; }
    }

    private final Map<String, DistrictWeather> cache = new ConcurrentHashMap<>();
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;

    public WeatherService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4500);
        factory.setReadTimeout(5500);
        this.restTemplate = new RestTemplate(factory);
    }

    public DistrictWeather getWeatherForDistrict(String district) {
        String cleanDist = MarketRecordIngestionService.normalizeDistrict(
                (district != null && !district.trim().isEmpty()) ? district.split(",")[0].trim() : "Pune");
        String key = cleanDist.toLowerCase();

        DistrictWeather cached = cache.get(key);
        if (cached != null && cached.getFetchedAt() != null) {
            long ttlMinutes = cached.isLiveAvailable() ? CACHE_TTL_MINUTES : 2L;
            if (Duration.between(cached.getFetchedAt(), LocalDateTime.now()).toMinutes() < ttlMinutes) {
                return cached;
            }
        }

        double[] coords = MaharashtraGeoCatalog.getCoordinatesOrDefault(cleanDist);
        DistrictWeather fresh = new DistrictWeather();
        fresh.setDistrict(cleanDist);
        fresh.setAnnualRainfallBaselineMm(coords[2]);
        fresh.setClimateZone(coords[2] >= 1000 ? "High Rainfall Zone"
                : (coords[2] < 650 ? "Semi-Arid Rainshadow" : "Moderate Monsoon Belt"));

        try {
            String url = String.format(java.util.Locale.US,
                    "https://api.open-meteo.com/v1/forecast?latitude=%.4f&longitude=%.4f&current=temperature_2m,relative_humidity_2m,wind_speed_10m,precipitation,weather_code&daily=temperature_2m_min,temperature_2m_max,precipitation_sum,precipitation_probability_max,weather_code&forecast_days=3&timezone=Asia/Kolkata",
                    coords[0], coords[1]);
            String raw = restTemplate.getForObject(java.net.URI.create(url), String.class);
            JsonNode root = objectMapper.readTree(raw);
            JsonNode cur = root.path("current");
            JsonNode daily = root.path("daily");

            if (!cur.isMissingNode() && cur.has("temperature_2m")) {
                double temp = cur.path("temperature_2m").asDouble();
                int hum = (int) Math.round(cur.path("relative_humidity_2m").asDouble());
                double wind = cur.path("wind_speed_10m").asDouble();
                double precip = cur.path("precipitation").asDouble(0.0);
                int wCode = cur.path("weather_code").asInt(-1);

                fresh.setLiveAvailable(true);
                fresh.setCached(false);
                fresh.setTemperatureC(round1(temp));
                fresh.setHumidityPct(hum);
                fresh.setWindKmh(round1(wind));
                fresh.setPrecipitationMm(round1(precip));
                fresh.setConditionCode(mapWeatherCode(wCode, precip, hum));
                fresh.setFetchedAt(LocalDateTime.now());

                // Parse 3-day daily forecast & today's min/max/rain probability
                List<DailyForecast> forecasts = new ArrayList<>();
                JsonNode dates = daily.path("time");
                JsonNode mins = daily.path("temperature_2m_min");
                JsonNode maxs = daily.path("temperature_2m_max");
                JsonNode pSums = daily.path("precipitation_sum");
                JsonNode pProbs = daily.path("precipitation_probability_max");
                JsonNode dCodes = daily.path("weather_code");

                if (dates.isArray()) {
                    for (int i = 0; i < dates.size(); i++) {
                        DailyForecast df = new DailyForecast();
                        df.setDate(dates.get(i).asText());
                        if (mins.isArray() && i < mins.size()) df.setMinTempC(round1(mins.get(i).asDouble()));
                        if (maxs.isArray() && i < maxs.size()) df.setMaxTempC(round1(maxs.get(i).asDouble()));
                        double dp = (pSums.isArray() && i < pSums.size()) ? pSums.get(i).asDouble(0.0) : 0.0;
                        df.setPrecipitationMm(round1(dp));
                        if (pProbs.isArray() && i < pProbs.size() && !pProbs.get(i).isNull()) {
                            df.setPrecipProbabilityPct(pProbs.get(i).asInt());
                        }
                        int dc = (dCodes.isArray() && i < dCodes.size()) ? dCodes.get(i).asInt(-1) : -1;
                        df.setConditionCode(mapWeatherCode(dc, dp, 60));
                        forecasts.add(df);
                    }
                    if (!forecasts.isEmpty()) {
                        fresh.setMinTempC(forecasts.get(0).getMinTempC());
                        fresh.setMaxTempC(forecasts.get(0).getMaxTempC());
                        fresh.setPrecipitationProbabilityPct(forecasts.get(0).getPrecipProbabilityPct());
                    }
                }
                fresh.setForecast(forecasts);
                cache.put(key, fresh);
                return fresh;
            }
        } catch (Exception e) {
            log.warn("Open-Meteo weather lookup failed for {}: {}", cleanDist, e.getMessage());
            fresh.setErrorMessage("Live weather service unreachable: " + e.getMessage());
        }

        if (cached != null) {
            cached.setCached(true);
            return cached;
        }

        fresh.setLiveAvailable(false);
        fresh.setConditionCode("UNAVAILABLE");
        fresh.setFetchedAt(LocalDateTime.now());
        cache.put(key, fresh);
        return fresh;
    }

    private String mapWeatherCode(int wmoCode, double precipMm, int humidity) {
        if (precipMm > 0.2 || (wmoCode >= 51 && wmoCode <= 86)) return "RAINY";
        if (wmoCode >= 95) return "STORM";
        if (wmoCode == 45 || wmoCode == 48) return "FOGGY";
        if (wmoCode == 0) return "SUNNY";
        if (wmoCode == 1 || wmoCode == 2 || wmoCode == 3) return "PARTLY_CLOUDY";
        return humidity > 70 ? "PARTLY_CLOUDY" : "SUNNY";
    }

    private double round1(double val) {
        return Math.round(val * 10.0) / 10.0;
    }
}
