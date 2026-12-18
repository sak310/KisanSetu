package com.kisansetu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kisansetu.dto.FarmDto;
import com.kisansetu.dto.FarmPredictionBundleDto;
import com.kisansetu.dto.MarketAnalysisDto;
import com.kisansetu.dto.SchemeDto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestTemplate;

import java.util.*;

/**
 * Grounded Agricultural Expert Assistant backed by authenticated farm, weather,
 * market prediction, nearby mandi, and scheme data.
 * Optionally delegates natural-language generation to an external configured LLM
 * (GEMINI_API_KEY or OPENAI_API_KEY) without ever exposing farmer PII or frontend keys.
 */
@Service
public class AgriculturalChatbotService {

    private static final Logger log = LoggerFactory.getLogger(AgriculturalChatbotService.class);

    @Value("${kisansetu.ai.gemini-api-key:}")
    private String geminiApiKey;

    @Value("${kisansetu.ai.openai-api-key:}")
    private String openaiApiKey;

    @Value("${kisansetu.ai.gemini-model:gemini-2.0-flash}")
    private String geminiModel;

    @Value("${kisansetu.ai.openai-model:gpt-4o-mini}")
    private String openaiModel;

    @Autowired(required = false)
    private FarmService farmService;

    @Autowired(required = false)
    private CropRecommendationEngineService recommendationEngineService;

    @Autowired(required = false)
    private MarketService marketService;

    @Autowired(required = false)
    private WeatherService weatherService;

    @Autowired(required = false)
    private NearbyMandiService nearbyMandiService;

    @Autowired(required = false)
    private SchemeService schemeService;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RestTemplate restTemplate;

    public AgriculturalChatbotService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(4000);
        factory.setReadTimeout(12000);
        this.restTemplate = new RestTemplate(factory);
    }

    public Map<String, Object> getHealthStatus() {
        boolean hasGemini = hasText(geminiApiKey);
        boolean hasOpenAi = hasText(openaiApiKey);
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("status", "UP");
        out.put("externalLlmConfigured", hasGemini || hasOpenAi);
        out.put("provider", hasGemini ? "GEMINI_API" : (hasOpenAi ? "OPENAI_API" : "NONE_CONFIGURED"));
        out.put("mode", (hasGemini || hasOpenAi) ? "GENERATIVE_AI_WITH_VERIFIED_DATA" : "GROUNDED_DATA_LOOKUP_ONLY");
        out.put("configurationHint", (hasGemini || hasOpenAi)
                ? "External AI provider active via backend environment configuration."
                : "No external AI API key configured. Set GEMINI_API_KEY or OPENAI_API_KEY in backend environment variables to enable full generative AI responses. Currently answering using verified KisanSetu database/weather/market facts only.");
        return out;
    }

    public Map<String, Object> answerFarmerQuestion(
            Long userId,
            String question,
            String cropOverride,
            String districtOverride,
            String language) {
        String q = question != null ? question.trim() : "";
        String lang = (language != null && (language.equalsIgnoreCase("mr") || language.equalsIgnoreCase("hi")))
                ? language.toLowerCase() : "en";

        if (q.isEmpty()) {
            Map<String, Object> err = new LinkedHashMap<>();
            err.put("reply", localize("Please enter an agricultural question.", "कृपया तुमचा कृषी विषयक प्रश्न विचारा.", "कृपया अपना कृषि प्रश्न लिखें।", lang));
            err.put("responseType", "VALIDATION");
            return err;
        }

        // 1. Gather non-PII agricultural context strictly for authenticated userId
        FarmDto farm = null;
        if (userId != null && farmService != null) {
            try {
                farm = farmService.getFarmByUserId(userId);
            } catch (Exception ignored) {}
        }

        String district = hasText(districtOverride) ? MarketRecordIngestionService.normalizeDistrict(districtOverride)
                : (farm != null && hasText(farm.getDistrict()) ? farm.getDistrict() : "Pune");
        String activeCrop = hasText(cropOverride) ? CropTaxonomyCatalog.standardizeCropName(cropOverride)
                : (farm != null && hasText(farm.getCurrentCrops()) ? CropTaxonomyCatalog.standardizeCropName(farm.getCurrentCrops().split(",")[0].trim()) : "Onion");

        WeatherService.DistrictWeather weather = weatherService != null ? weatherService.getWeatherForDistrict(district) : null;
        MarketAnalysisDto market = marketService != null ? marketService.analyzeCropMarket(activeCrop, district, 3) : null;

        FarmPredictionBundleDto recBundle = null;
        if (recommendationEngineService != null && (q.toLowerCase().contains("crop") || q.toLowerCase().contains("recommend") || q.toLowerCase().contains("suitable") || q.contains("पीक") || q.contains("फसल") || q.contains("कोणते") || q.contains("कौन"))) {
            try {
                recBundle = recommendationEngineService.buildPredictionBundle(farm, activeCrop, null, district, null, null, null, 3);
            } catch (Exception ignored) {}
        }

        Map<String, Object> nearbyMandis = null;
        if (nearbyMandiService != null && (q.toLowerCase().contains("mandi") || q.toLowerCase().contains("market") || q.toLowerCase().contains("near") || q.toLowerCase().contains("closest") || q.contains("मंडी") || q.contains("बाजार"))) {
            try {
                nearbyMandis = nearbyMandiService.findNearbyMandis(activeCrop, district, farm != null ? farm.getVillage() : null, null, null, null, 3);
            } catch (Exception ignored) {}
        }

        List<SchemeDto> schemes = null;
        if (schemeService != null && (q.toLowerCase().contains("scheme") || q.toLowerCase().contains("yojana") || q.toLowerCase().contains("subsidy") || q.toLowerCase().contains("insurance") || q.contains("योजना") || q.contains("विमा") || q.contains("बीमा"))) {
            try {
                schemes = schemeService.getSchemes("all");
            } catch (Exception ignored) {}
        }

        String groundedFacts = buildGroundedContextSummary(farm, district, activeCrop, weather, market, recBundle, nearbyMandis, schemes);

        // 2. If Gemini or OpenAI key configured securely in backend, invoke LLM with strict grounding & safety rules
        String llmReply = null;
        String providerUsed = "GROUNDED_DATA_LOOKUP_ONLY";
        if (hasText(geminiApiKey)) {
            llmReply = callGeminiApi(q, groundedFacts, lang);
            if (hasText(llmReply)) providerUsed = "GEMINI_API";
        } else if (hasText(openaiApiKey)) {
            llmReply = callOpenAiApi(q, groundedFacts, lang);
            if (hasText(llmReply)) providerUsed = "OPENAI_API";
        }

        boolean aiGenerated = hasText(llmReply);
        String finalText = aiGenerated ? llmReply : buildStructuredVerifiedReply(q, farm, district, activeCrop, weather, market, recBundle, nearbyMandis, schemes, lang);

        Map<String, Object> out = new LinkedHashMap<>();
        out.put("reply", finalText);
        out.put("language", lang);
        out.put("providerUsed", providerUsed);
        out.put("externalAiConfigured", hasText(geminiApiKey) || hasText(openaiApiKey));
        out.put("dataDistinctionLabel", aiGenerated
                ? "AI-Assisted Response Grounded in Verified KisanSetu Data"
                : "Verified KisanSetu Database Advisory (No external LLM API key configured)");
        out.put("contextUsed", buildSafeContextBadgeMap(district, activeCrop, farm, weather, market));
        return out;
    }

    private String buildStructuredVerifiedReply(
            String q,
            FarmDto farm,
            String district,
            String crop,
            WeatherService.DistrictWeather weather,
            MarketAnalysisDto market,
            FarmPredictionBundleDto recBundle,
            Map<String, Object> nearbyMandis,
            List<SchemeDto> schemes,
            String lang) {
        String ql = q.toLowerCase();
        StringBuilder sb = new StringBuilder();

        if (ql.contains("price") || ql.contains("rate") || ql.contains("भाव") || ql.contains("दर") || ql.contains("supply") || ql.contains("demand") || ql.contains("arrival")) {
            sb.append(localize("[Verified Market & Supply Facts — " + crop + " (" + district + ")]\n",
                    "[सत्यापित बाजार व पुरवठा माहिती — " + crop + " (" + district + ")]\n",
                    "[सत्यापित मंडी एवं आपूर्ति तथ्य — " + crop + " (" + district + ")]\n", lang));
            if (market != null && market.isDataAvailable() && market.getCurrentPrice() != null) {
                sb.append("• ").append(localize("Latest Modal Price: ", "नवीनतम सरासरी भाव: ", "नवीनतम मोडल भाव: ", lang))
                  .append("₹").append(Math.round(market.getCurrentPrice())).append("/qtl (")
                  .append(market.getMarketName() != null ? market.getMarketName() : district)
                  .append(", ").append(market.getCurrentPriceDate()).append(")\n");
                if (market.isForecastAvailable() && market.getAverageExpectedPrice() != null) {
                    sb.append("• ").append(localize("Estimated Next-Months Avg (Uncertain): ", "पुढील काही महिन्यांचा अंदाजित भाव: ", "आगामी महीनों का अनुमानित औसत भाव: ", lang))
                      .append("₹").append(Math.round(market.getAverageExpectedPrice())).append("/qtl");
                    if (market.getForecastLowBound() != null && market.getForecastHighBound() != null) {
                        sb.append(" (range ₹").append(Math.round(market.getForecastLowBound())).append("–₹").append(Math.round(market.getForecastHighBound())).append(")");
                    }
                    sb.append("\n");
                }
                sb.append("• ").append(localize("Arrivals: ", "आवक: ", "आवक: ", lang))
                  .append(Boolean.TRUE.equals(market.getArrivalsAvailable()) && market.getArrivalQuintals() != null
                          ? Math.round(market.getArrivalQuintals()) + " qtl"
                          : localize("Arrival data unavailable in official OGD feed.", "अधिकृत OGD डेटामध्ये आवक आकडेवारी उपलब्ध नाही.", "आधिकारिक OGD डेटा में आवक डेटा उपलब्ध नहीं है।", lang))
                  .append("\n");
                if (market.getEstimatedDistrictSupplyTonnes() != null) {
                    sb.append("• ").append(localize("ML Est. District Supply: ", "ML अंदाजित जिल्हा पुरवठा: ", "ML अनुमानित जिला आपूर्ति: ", lang))
                      .append(Math.round(market.getEstimatedDistrictSupplyTonnes())).append(" T (").append(market.getExpectedSupplySignal()).append(")\n");
                }
            } else {
                sb.append("• ").append(localize("Verified market price records are currently unavailable for this filter.", "या निवडीसाठी बाजारभाव उपलब्ध नाहीत.", "इस चयन के लिए सत्यापित मंडी भाव उपलब्ध नहीं हैं।", lang)).append("\n");
            }
        } else if (ql.contains("mandi") || ql.contains("closest") || ql.contains("near") || ql.contains("जवळ") || ql.contains("नजदीक") || ql.contains("मंडी")) {
            sb.append(localize("[Verified Nearby Mandis — " + district + "]\n",
                    "[सत्यापित जवळच्या मंड्या — " + district + "]\n",
                    "[सत्यापित नजदीकी मंडियां — " + district + "]\n", lang));
            Object listObj = nearbyMandis != null ? nearbyMandis.get("mandis") : null;
            if (listObj instanceof List && !((List<?>) listObj).isEmpty()) {
                for (Object itemObj : ((List<?>) listObj)) {
                    @SuppressWarnings("unchecked")
                    Map<String, Object> m = (Map<String, Object>) itemObj;
                    sb.append("• ").append(m.get("mandiName")).append(" (").append(m.get("district")).append(") — ")
                      .append(m.get("roadDistanceKm") != null ? m.get("roadDistanceKm") + " km road" : m.get("distanceKm") + " km straight-line approx");
                    if (m.get("latestModalPrice") != null) {
                        sb.append(" | ₹").append(Math.round(((Number) m.get("latestModalPrice")).doubleValue())).append("/qtl");
                    }
                    sb.append("\n");
                }
            }
        } else if (ql.contains("rain") || ql.contains("weather") || ql.contains("water") || ql.contains("irrigat") || ql.contains("पाऊस") || ql.contains("हवामान") || ql.contains("बारिश") || ql.contains("सिंचन")) {
            sb.append(localize("[Weather & Water Guidance — " + district + "]\n",
                    "[हवामान व पाणी मार्गदर्शन — " + district + "]\n",
                    "[मौसम एवं सिंचाई मार्गदर्शन — " + district + "]\n", lang));
            if (weather != null && weather.isLiveAvailable()) {
                sb.append("• ").append(localize("Current Temp / Humidity / Rain: ", "सध्याचे तापमान / आर्द्रता / पाऊस: ", "वर्तमान तापमान / नमी / वर्षा: ", lang))
                  .append(weather.getTemperatureC()).append("°C, ").append(weather.getHumidityPct()).append("%, ").append(weather.getPrecipitationMm()).append(" mm.\n");
            }
            sb.append("• ").append(localize("If rainfall is deficit, prioritize drip/sprinkler micro-irrigation, mulching to conserve soil moisture, and drought-tolerant crops like Gram or Jowar rather than high-water crops unless assured irrigation exists.",
                    "पाऊस कमी असल्यास ठिबक/तुषार सिंचन, आच्छादन (मल्चिंग) वापरा आणि खात्रीशीर पाणी नसल्यास जास्त पाण्याच्या पिकांऐवजी हरभरा किंवा ज्वारी यांसारख्या कमी पाण्याच्या पिकांना प्राधान्य द्या.",
                    "वर्षा कम होने पर ड्रिप/स्प्रिंकलर सिंचाई, मल्चिंग का उपयोग करें और पर्याप्त सिंचाई न होने पर अधिक पानी वाली फसलों की बजाय चना या ज्वार जैसी कम पानी वाली फसलें चुनें।", lang)).append("\n");
        } else if (ql.contains("scheme") || ql.contains("yojana") || ql.contains("subsidy") || ql.contains("insurance") || ql.contains("योजना") || ql.contains("विमा") || ql.contains("बीमा")) {
            sb.append(localize("[Verified Farmer Schemes]\n", "[सत्यापित सरकारी योजना]\n", "[सत्यापित सरकारी योजनाएं]\n", lang));
            if (schemes != null && !schemes.isEmpty()) {
                for (int i = 0; i < Math.min(4, schemes.size()); i++) {
                    SchemeDto s = schemes.get(i);
                    sb.append("• ").append(s.getTitle()).append(" — ").append(s.getApplicationLink()).append("\n");
                }
            }
            sb.append("• ").append(localize("Always verify official eligibility and application status on .gov.in portals or your District Agriculture Office (Helpline: 1800-180-1551).",
                    "कृपया अधिकृत पात्रता व अर्जाची स्थिती नेहमी .gov.in पोर्टल किंवा जिल्हा कृषी कार्यालयात (हेल्पलाइन: 1800-180-1551) तपासा.",
                    "कृपया पात्रता और आवेदन स्थिति हमेशा .gov.in पोर्टल या जिला कृषि कार्यालय (हेल्पलाइन: 1800-180-1551) से जांचें।", lang)).append("\n");
        } else if (ql.contains("pest") || ql.contains("disease") || ql.contains("spray") || ql.contains("fertilizer") || ql.contains("manure") || ql.contains("रोग") || ql.contains("कीड") || ql.contains("कीट") || ql.contains("खत")) {
            sb.append(localize("[General Agronomy & Safety Advisory]\n", "[सामान्य कृषी व सुरक्षितता सल्ला]\n", "[सामान्य कृषि एवं सुरक्षा सलाह]\n", lang));
            sb.append("• ").append(localize("Inspect leaf undersides, stem base, and soil moisture before applying any treatment. Use Soil Health Card nutrient status where available and apply well-decomposed FYM/organic compost cleanly.",
                    "कोणतीही फवारणी करण्यापूर्वी पाने व मुळे तपासा. मृदा आरोग्य पत्रिकेनुसार खतमात्रा द्या आणि शेणखत/सेंद्रिय खताचा संतुलित वापर करा.",
                    "किसी भी छिड़काव से पहले पत्तियों और जड़ों की जांच करें। मृदा स्वास्थ्य कार्ड के अनुसार खाद और सड़ी हुई गोबर खाद का उपयोग करें।", lang)).append("\n");
            sb.append("• ").append(localize("SAFETY NOTICE: For severe pest/disease outbreaks or chemical dosage, always consult a licensed agronomist or your nearest KVK / Taluka Agriculture Officer.",
                    "महत्त्वाची सूचना: गंभीर कीड/रोग प्रादुर्भावासाठी किंवा रासायनिक औषधांच्या प्रमाणासाठी नेहमी जवळचे KVK किंवा तालुका कृषी अधिकारी यांचा सल्ला घ्या.",
                    "सुरक्षा सूचना: गंभीर कीट/रोग या रासायनिक उपचार के लिए कृपया नजदीकी कृषि विज्ञान केंद्र (KVK) या कृषि अधिकारी से सलाह अवश्य लें।", lang)).append("\n");
        } else {
            sb.append(localize("[Personalized Crop & Farm Recommendation Summary — " + district + "]\n",
                    "[तुमच्या शेतीनुसार पीक शिफारस सारांश — " + district + "]\n",
                    "[आपके खेत के अनुसार फसल सलाह सारांश — " + district + "]\n", lang));
            if (farm != null) {
                sb.append("• ").append(localize("Your Farm: ", "तुमचे शेत: ", "आपका खेत: ", lang))
                  .append(farm.getTotalArea() != null ? farm.getTotalArea() + " " + farm.getLandUnit() : "Area not provided")
                  .append(", ").append(farm.getSoilType() != null ? farm.getSoilType() : "Soil unknown")
                  .append(", ").append(farm.getIrrigationType() != null ? farm.getIrrigationType() : "Irrigation unknown").append("\n");
            }
            if (recBundle != null && recBundle.getRecommendations() != null && !recBundle.getRecommendations().isEmpty()) {
                for (int i = 0; i < Math.min(3, recBundle.getRecommendations().size()); i++) {
                    FarmPredictionBundleDto.CropSuitabilityItem c = recBundle.getRecommendations().get(i);
                    sb.append("• #").append(i + 1).append(" ").append(c.getCropName())
                      .append(" — Suitability ").append(Math.round(c.getSuitabilityScore())).append("% (").append(c.getExplanationSummary()).append(")\n");
                }
            }
            if (market != null && market.isDataAvailable() && market.getCurrentPrice() != null) {
                sb.append("• ").append(crop).append(" Modal Price: ₹").append(Math.round(market.getCurrentPrice())).append("/qtl (").append(market.getCurrentPriceDate()).append(")\n");
            }
        }

        sb.append("\n").append(localize("Note: Forecasts and supply signals carry market & weather uncertainty and do not guarantee yields or profits. (Mode: Verified Data Lookup; set GEMINI_API_KEY or OPENAI_API_KEY in backend env for generative AI).",
                "टीप: बाजारभाव व उत्पादन अंदाज हे हवामान व बाजारातील बदलांवर अवलंबून असतात; नफ्याची हमी दिली जात नाही. (सत्यापित डेटा प्रणाली).",
                "नोट: भाव और उपज अनुमान बाजार व मौसम की अनिश्चितता पर आधारित हैं; लाभ की गारंटी नहीं है। (सत्यापित डेटा मोड)।", lang));
        return sb.toString();
    }

    private String buildGroundedContextSummary(
            FarmDto farm, String district, String crop,
            WeatherService.DistrictWeather weather, MarketAnalysisDto market,
            FarmPredictionBundleDto recBundle, Map<String, Object> nearbyMandis, List<SchemeDto> schemes) {
        StringBuilder sb = new StringBuilder();
        sb.append("District=").append(district).append(", ActiveCrop=").append(crop);
        if (farm != null) {
            sb.append(", Area=").append(farm.getTotalArea()).append(" ").append(farm.getLandUnit())
              .append(", Soil=").append(farm.getSoilType())
              .append(", Irrigation=").append(farm.getIrrigationType())
              .append(", Water=").append(farm.getWaterAvailability())
              .append(", Season=").append(farm.getSowingSeason());
        }
        if (weather != null && weather.isLiveAvailable()) {
            sb.append(" | Weather: ").append(weather.getTemperatureC()).append("C, Humidity ").append(weather.getHumidityPct()).append("%, Rain ").append(weather.getPrecipitationMm()).append("mm");
        }
        if (market != null && market.isDataAvailable()) {
            sb.append(" | Market: ModalPrice=").append(market.getCurrentPrice()).append(" INR/qtl on ").append(market.getCurrentPriceDate())
              .append(", ArrivalsAvailable=").append(market.getArrivalsAvailable())
              .append(", EstSupplySignal=").append(market.getExpectedSupplySignal());
        }
        return sb.toString();
    }

    private Map<String, Object> buildSafeContextBadgeMap(String district, String crop, FarmDto farm, WeatherService.DistrictWeather w, MarketAnalysisDto m) {
        Map<String, Object> ctx = new LinkedHashMap<>();
        ctx.put("district", district);
        ctx.put("crop", crop);
        ctx.put("irrigationType", farm != null ? farm.getIrrigationType() : null);
        ctx.put("liveWeatherAvailable", w != null && w.isLiveAvailable());
        ctx.put("marketPriceAvailable", m != null && m.isDataAvailable());
        return ctx;
    }

    private String callGeminiApi(String question, String facts, String lang) {
        try {
            String url = "https://generativelanguage.googleapis.com/v1beta/models/" + geminiModel + ":generateContent?key=" + geminiApiKey.trim();
            String sys = "You are KisanSetu Agricultural Expert Assistant. Answer strictly in language code '" + lang
                    + "' (en=English, mr=Marathi, hi=Hindi). Use only verified facts provided below; clearly separate verified data from general agronomy advice; never guarantee yields/profits; recommend consulting a licensed agronomist/KVK for serious pest/chemical cases. Grounded context: " + facts;
            Map<String, Object> part = Collections.singletonMap("text", sys + "\n\nFarmer question: " + question);
            Map<String, Object> content = Collections.singletonMap("parts", Collections.singletonList(part));
            Map<String, Object> body = Collections.singletonMap("contents", Collections.singletonList(content));
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            ResponseEntity<String> resp = restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
            JsonNode root = objectMapper.readTree(resp.getBody());
            JsonNode textNode = root.path("candidates").path(0).path("content").path("parts").path(0).path("text");
            return textNode.isTextual() ? textNode.asText() : null;
        } catch (Exception e) {
            log.warn("Gemini API fallback triggered: {}", e.getMessage());
            return null;
        }
    }

    private String callOpenAiApi(String question, String facts, String lang) {
        try {
            String url = "https://api.openai.com/v1/chat/completions";
            String sys = "You are KisanSetu Agricultural Expert Assistant. Respond in language '" + lang
                    + "'. Ground your reply strictly in the verified facts supplied, avoid promising yields/profits, and recommend KVK/agronomists for serious pest/chemical treatments. Context: " + facts;
            List<Map<String, String>> msgs = Arrays.asList(
                    mapOf("role", "system", "content", sys),
                    mapOf("role", "user", "content", question)
            );
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("model", openaiModel);
            body.put("messages", msgs);
            body.put("temperature", 0.3);
            HttpHeaders headers = new HttpHeaders();
            headers.setContentType(MediaType.APPLICATION_JSON);
            headers.setBearerAuth(openaiApiKey.trim());
            ResponseEntity<String> resp = restTemplate.exchange(url, HttpMethod.POST, new HttpEntity<>(body, headers), String.class);
            JsonNode root = objectMapper.readTree(resp.getBody());
            JsonNode contentNode = root.path("choices").path(0).path("message").path("content");
            return contentNode.isTextual() ? contentNode.asText() : null;
        } catch (Exception e) {
            log.warn("OpenAI API fallback triggered: {}", e.getMessage());
            return null;
        }
    }

    private Map<String, String> mapOf(String k1, String v1, String k2, String v2) {
        Map<String, String> m = new LinkedHashMap<>();
        m.put(k1, v1);
        m.put(k2, v2);
        return m;
    }

    private String localize(String en, String mr, String hi, String lang) {
        if ("mr".equals(lang)) return mr;
        if ("hi".equals(lang)) return hi;
        return en;
    }

    private boolean hasText(String s) {
        return s != null && !s.trim().isEmpty();
    }
}
