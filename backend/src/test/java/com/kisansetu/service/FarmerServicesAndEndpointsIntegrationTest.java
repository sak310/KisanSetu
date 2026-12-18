package com.kisansetu.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "kisansetu.admin.username=intadmin",
        "kisansetu.admin.password=IntAdmin@2026",
        "kisansetu.market.sync.startup-enabled=false",
        "kisansetu.market.sync.enabled=false"
})
@AutoConfigureMockMvc
class FarmerServicesAndEndpointsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private HistoricalDataWarehouseService historicalDataWarehouseService;

    @MockBean
    private AgmarknetCsvImportService agmarknetCsvImportService;

    @MockBean
    private DataGovMarketSyncService dataGovMarketSyncService;

    @Test
    void profileSummaryReflectsLatestSavedFarmDetailsImmediately() throws Exception {
        MvcResult loginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"farmer\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String farmerJwt = objectMapper.readTree(loginRes.getResponse().getContentAsString()).get("token").asText();

        String farmUpdate = "{"
                + "\"totalArea\":8.5,"
                + "\"cultivatedArea\":7.5,"
                + "\"irrigatedArea\":5.0,"
                + "\"rainfedArea\":2.5,"
                + "\"landUnit\":\"ACRE\","
                + "\"soilType\":\"Red\","
                + "\"irrigationType\":\"Sprinkler\","
                + "\"farmingMethod\":\"Organic\","
                + "\"currentCrops\":\"Tomato\","
                + "\"preferredCrops\":\"Tomato, Grapes\","
                + "\"previousCrops\":\"Gram\","
                + "\"sowingSeason\":\"Kharif\","
                + "\"expectedHarvestPeriod\":\"Oct-Nov\","
                + "\"district\":\"Nashik\""
                + "}";

        mockMvc.perform(post("/api/v1/farmer/farm")
                        .header("Authorization", "Bearer " + farmerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(farmUpdate))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentCrops").value("Tomato"));

        mockMvc.perform(get("/api/v1/farmer/profile")
                        .header("Authorization", "Bearer " + farmerJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.farmArea").value(8.5))
                .andExpect(jsonPath("$.irrigatedArea").value(5.0))
                .andExpect(jsonPath("$.rainfedArea").value(2.5))
                .andExpect(jsonPath("$.soilType").value("Red"))
                .andExpect(jsonPath("$.irrigationType").value("Sprinkler"))
                .andExpect(jsonPath("$.farmingMethod").value("Organic"))
                .andExpect(jsonPath("$.currentCrop").value("Tomato"))
                .andExpect(jsonPath("$.preferredCrops").value("Tomato, Grapes"));
    }

    @Test
    void nearbyMandisSchemesOfficesChatbotAndAdminMonitoringWorkEndToEnd() throws Exception {
        mockMvc.perform(get("/api/v1/market/nearby")
                        .param("crop", "Onion"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationProvided").value(false))
                .andExpect(jsonPath("$.locationPromptRequired").value(true))
                .andExpect(jsonPath("$.mandis").isEmpty());

        mockMvc.perform(get("/api/v1/market/nearby")
                        .param("crop", "Onion")
                        .param("district", "Pune")
                        .param("lat", "18.5204")
                        .param("lon", "73.8567"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.locationProvided").value(true))
                .andExpect(jsonPath("$.referenceSource").value("BROWSER_GPS_CONSENTED"))
                .andExpect(jsonPath("$.mandis").isArray());

        mockMvc.perform(get("/api/v1/schemes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].requiredDocuments").isNotEmpty())
                .andExpect(jsonPath("$[0].officialSource").isNotEmpty())
                .andExpect(jsonPath("$[0].lastVerifiedDate").isNotEmpty())
                .andExpect(jsonPath("$[0].shortDescriptionMr").isNotEmpty())
                .andExpect(jsonPath("$[0].shortDescriptionHi").isNotEmpty())
                .andExpect(jsonPath("$[0].benefitsMr").isNotEmpty())
                .andExpect(jsonPath("$[0].requiredDocumentsHi").isNotEmpty());

        mockMvc.perform(get("/api/v1/schemes/offices/nearby")
                        .param("district", "Pune")
                        .param("lat", "18.5204")
                        .param("lon", "73.8567"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.offices", hasSize(greaterThan(0))))
                .andExpect(jsonPath("$.offices[0].distanceKm").isNumber());

        // Chatbot auth enforcement & grounded replies in EN / MR / HI
        mockMvc.perform(get("/api/v1/chatbot/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.configurationHint").isNotEmpty());

        mockMvc.perform(post("/api/v1/chatbot/ask")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Current price?\"}"))
                .andExpect(status().isUnauthorized());

        MvcResult farmerLogin = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"farmer\",\"password\":\"password123\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String farmerJwt = objectMapper.readTree(farmerLogin.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(post("/api/v1/chatbot/ask")
                        .header("Authorization", "Bearer " + farmerJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Which crop is suitable?\",\"language\":\"mr\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.language").value("mr"))
                .andExpect(jsonPath("$.reply").isNotEmpty());

        MvcResult adminLogin = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"intadmin\",\"password\":\"IntAdmin@2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String adminJwt = objectMapper.readTree(adminLogin.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/v1/admin/monitoring/market-api")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.schemeSourcesStatus.totalActiveSchemes").isNumber())
                .andExpect(jsonPath("$.chatbotHealth.status").value("UP"));
    }
}
