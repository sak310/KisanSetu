package com.kisansetu.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "kisansetu.admin.username=fdadmin",
        "kisansetu.admin.password=FdAdmin@2026",
        "kisansetu.market.sync.startup-enabled=false",
        "kisansetu.market.sync.enabled=false"
})
@AutoConfigureMockMvc
class FarmerFarmDashboardIntegrationTest {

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

    @MockBean
    private PythonMlClientService pythonMlClientService;

    private String registerFreshFarmer(String suffix) throws Exception {
        String body = "{"
                + "\"username\":\"fd_user_" + suffix + "\","
                + "\"password\":\"Password@123\","
                + "\"fullName\":\"Test Farmer " + suffix + "\","
                + "\"mobile\":\"97" + suffix + "\","
                + "\"district\":\"Pune\","
                + "\"taluka\":\"Ambegaon\","
                + "\"village\":\"Manchar\""
                + "}";
        MvcResult res = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private byte[] makeLeafPngBytes() throws Exception {
        BufferedImage img = new BufferedImage(128, 128, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setColor(new Color(45, 130, 50));
        g.fillRect(0, 0, 128, 128);
        g.setColor(new Color(110, 65, 30));
        g.fillOval(30, 30, 50, 45);
        g.dispose();
        ByteArrayOutputStream baos = new ByteArrayOutputStream();
        ImageIO.write(img, "png", baos);
        return baos.toByteArray();
    }

    @Test
    void currentCropsProgressGuidanceLogsHarvestAndSecurityIsolationWorkEndToEnd() throws Exception {
        String farmerAToken = registerFreshFarmer("11223344");
        String farmerBToken = registerFreshFarmer("55667788");

        // 1. Fresh farmer has NO auto-copied current crops from preferred crops
        mockMvc.perform(get("/api/v1/farmer/crops/current")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(0)));

        // 2. Add Tomato & Onion crops explicitly
        MvcResult addTomato = mockMvc.perform(post("/api/v1/farmer/crops/current")
                        .header("Authorization", "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cropName\":\"Tomato\",\"variety\":\"Abhinav\",\"cultivatedArea\":2.5,\"sowingDate\":\"2026-11-10\",\"growthStage\":\"GROWING\",\"season\":\"Rabi\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cropName").value("Tomato"))
                .andExpect(jsonPath("$.growthStage").value("GROWING"))
                .andReturn();
        long tomatoId = objectMapper.readTree(addTomato.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/v1/farmer/crops/current")
                        .header("Authorization", "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"cropName\":\"Onion\",\"variety\":\"Bhima Shakti\",\"cultivatedArea\":3.0,\"sowingDate\":\"2026-11-01\",\"growthStage\":\"FLOWERING\",\"season\":\"Rabi\"}"))
                .andExpect(status().isOk());

        // 3. Cross-farmer ownership guard prevents Farmer B from updating Farmer A's crop
        mockMvc.perform(put("/api/v1/farmer/crops/current/" + tomatoId)
                        .header("Authorization", "Bearer " + farmerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"growthStage\":\"HARVESTING\"}"))
                .andExpect(status().isNotFound());

        // 4. Progress Pie Chart measures crop counts cleanly (not acreage mixed)
        mockMvc.perform(get("/api/v1/farmer/crops/progress")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.measurementUnit").value("CROP_COUNT"))
                .andExpect(jsonPath("$.totalCrops").value(2))
                .andExpect(jsonPath("$.activeCropsCount").value(2));

        // 5. Log Irrigation & Fertilizer + check Guidance
        mockMvc.perform(post("/api/v1/farmer/irrigation/logs")
                        .header("Authorization", "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentCropId\":" + tomatoId + ",\"irrigationDate\":\"2026-12-12\",\"waterQuantityLiters\":1200,\"irrigationMethod\":\"Drip\",\"taskStatus\":\"COMPLETED\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cropName").value("Tomato"));

        mockMvc.perform(post("/api/v1/farmer/fertilizer/logs")
                        .header("Authorization", "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"currentCropId\":" + tomatoId + ",\"fertilizerName\":\"Vermicompost\",\"nutrientCategory\":\"ORGANIC\",\"applicationDate\":\"2026-12-10\",\"quantity\":250}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fertilizerName").value("Vermicompost"));

        mockMvc.perform(get("/api/v1/farmer/farm-guidance")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cropUpdates", hasSize(2)))
                .andExpect(jsonPath("$.irrigationSchedules", hasSize(2)))
                .andExpect(jsonPath("$.fertilizerGuidance", hasSize(2)))
                .andExpect(jsonPath("$.cropHealthDashboard").exists());

        // 6. Harvest Tomato -> archives cleanly to Previous Crops with real revenue/expenses
        mockMvc.perform(post("/api/v1/farmer/crops/current/" + tomatoId + "/harvest")
                        .header("Authorization", "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"actualYield\":180,\"sellingPrice\":1200,\"mandiSold\":\"Manchar\",\"cultivationExpenses\":90000,\"moveToPrevious\":true}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.movedToPrevious").value(true))
                .andExpect(jsonPath("$.previousCrop.totalRevenue").value(216000.0));

        mockMvc.perform(get("/api/v1/farmer/crops/previous")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.records", hasSize(1)))
                .andExpect(jsonPath("$.cropSummaries[0].netProfit").value(126000.0));

        // 7. Disease Upload Validation & Privacy Isolation
        MockMultipartFile badFile = new MockMultipartFile("file", "notes.txt", "text/plain", "not-an-image".getBytes());
        mockMvc.perform(multipart("/api/v1/farmer/diseases/analyze")
                        .file(badFile)
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isBadRequest());

        java.util.Map<String, Object> mockMl = new java.util.LinkedHashMap<>();
        mockMl.put("available", true);
        mockMl.put("reliable", true);
        mockMl.put("architecture", "MobileNetV2");
        mockMl.put("classKey", "Tomato___Early_blight");
        mockMl.put("identifiedCrop", "Tomato");
        mockMl.put("isHealthy", false);
        mockMl.put("confidencePct", 88.4);
        when(pythonMlClientService.predictPlantDisease(any(), any(), any())).thenReturn(mockMl);

        MockMultipartFile leafPng = new MockMultipartFile("file", "leaf.png", "image/png", makeLeafPngBytes());
        MvcResult scanRes = mockMvc.perform(multipart("/api/v1/farmer/diseases/analyze")
                        .file(leafPng)
                        .param("selectedCrop", "Tomato")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reliable").value(true))
                .andExpect(jsonPath("$.diseaseKey").value("Tomato___Early_blight"))
                .andReturn();
        JsonNode scanJson = objectMapper.readTree(scanRes.getResponse().getContentAsString());
        long analysisId = scanJson.get("id").asLong();

        // Owner can fetch protected image; Farmer B & unauth cannot!
        mockMvc.perform(get("/api/v1/farmer/diseases/image/" + analysisId)
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/png"));

        mockMvc.perform(get("/api/v1/farmer/diseases/image/" + analysisId)
                        .header("Authorization", "Bearer " + farmerBToken))
                .andExpect(status().isNotFound());

        assertNotNull(PlantDiseaseKnowledgeBase.lookup("Tomato___Early_blight"));
        assertNull(PlantDiseaseKnowledgeBase.lookup("Onion___Purple_blotch"));

        // 8. Profile Email Update, Uniqueness, Permanent Photo Upload, Logout/Relogin & Admin Visibility
        mockMvc.perform(put("/api/v1/farmer/profile")
                        .header("Authorization", "Bearer " + farmerAToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"permanent.ramesh@kisansetu.in\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("permanent.ramesh@kisansetu.in"));

        // Farmer B cannot reuse Farmer A's email
        mockMvc.perform(put("/api/v1/farmer/profile")
                        .header("Authorization", "Bearer " + farmerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"permanent.ramesh@kisansetu.in\"}"))
                .andExpect(status().isBadRequest());

        // Duplicate case-insensitive username rejected on register
        mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"FD_USER_11223344\",\"password\":\"Password@123\",\"fullName\":\"Dup User\",\"mobile\":\"9998887776\",\"district\":\"Pune\",\"taluka\":\"Haveli\",\"village\":\"Wagholi\"}"))
                .andExpect(status().isBadRequest());

        // Upload persistent profile photo
        MockMultipartFile avatarPng = new MockMultipartFile("file", "avatar.png", "image/png", makeLeafPngBytes());
        MvcResult photoRes = mockMvc.perform(multipart("/api/v1/farmer/profile/photo")
                        .file(avatarPng)
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profilePhotoUrl").value("/api/v1/farmer/profile/photo"))
                .andReturn();
        long farmerAId = objectMapper.readTree(photoRes.getResponse().getContentAsString()).get("id").asLong();

        // Logout & Login again: account, email, photo, previous crops & disease scans remain intact!
        mockMvc.perform(post("/api/v1/auth/logout")
                        .header("Authorization", "Bearer " + farmerAToken))
                .andExpect(status().isOk());

        MvcResult reloginRes = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"fd_user_11223344\",\"password\":\"Password@123\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("permanent.ramesh@kisansetu.in"))
                .andExpect(jsonPath("$.profilePhotoUrl").value("/api/v1/farmer/profile/photo"))
                .andReturn();
        String reloginToken = objectMapper.readTree(reloginRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/v1/farmer/profile/photo")
                        .header("Authorization", "Bearer " + reloginToken))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/png"));

        // Admin searches by email & views full Farmer Detail (without exposing passwords)
        MvcResult adminLoginRes = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"fdadmin\",\"password\":\"FdAdmin@2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String adminToken = objectMapper.readTree(adminLoginRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/v1/admin/farmers?search=permanent.ramesh@")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andExpect(jsonPath("$.content[0].email").value("permanent.ramesh@kisansetu.in"))
                .andExpect(jsonPath("$.content[0].previousCropCount").value(1));

        MvcResult adminDetailRes = mockMvc.perform(get("/api/v1/admin/farmers/" + farmerAId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personal.email").value("permanent.ramesh@kisansetu.in"))
                .andExpect(jsonPath("$.personal.hasProfilePhoto").value(true))
                .andExpect(jsonPath("$.previousCrops", hasSize(1)))
                .andExpect(jsonPath("$.diseaseHistory", hasSize(1)))
                .andExpect(jsonPath("$.personal.password").doesNotExist())
                .andReturn();
        assertFalse(adminDetailRes.getResponse().getContentAsString().contains("$2a$"));

        mockMvc.perform(get("/api/v1/admin/farmers/" + farmerAId + "/photo")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("image/png"));

        // Farmer role forbidden on Admin endpoint
        mockMvc.perform(get("/api/v1/admin/farmers/" + farmerAId + "/photo")
                        .header("Authorization", "Bearer " + reloginToken))
                .andExpect(status().isForbidden());

        // 9. Admin Dashboard Cleanup + Farmer-Admin Messaging & Notification Flow + Isolation
        mockMvc.perform(get("/api/v1/admin/dashboard")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.districtDistribution").isArray())
                .andExpect(jsonPath("$.registrationTrend").isArray())
                .andExpect(jsonPath("$.stateDistribution").doesNotExist())
                .andExpect(jsonPath("$.landAreaDistribution").doesNotExist())
                .andExpect(jsonPath("$.cropPreferences").doesNotExist());

        // Farmer A sends a message to Admin
        MvcResult msgRes = mockMvc.perform(post("/api/v1/farmer/messages")
                        .header("Authorization", "Bearer " + reloginToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"subject\":\"Drip Filter Query\",\"category\":\"FARMING_SUPPORT\",\"message\":\"Need guidance on drip fertigation timing.\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.messages", hasSize(1)))
                .andReturn();
        long ticketId = objectMapper.readTree(msgRes.getResponse().getContentAsString()).get("id").asLong();

        // Admin sees unread notification & message, then replies
        mockMvc.perform(get("/api/v1/notifications/unread-count")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(1)));

        mockMvc.perform(get("/api/v1/admin/messages?search=Drip&category=FARMING_SUPPORT&status=OPEN")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)));

        mockMvc.perform(post("/api/v1/admin/messages/" + ticketId + "/reply")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Run Venturi fertigation twice weekly during flowering.\",\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.messages", hasSize(2)));

        // Farmer B cannot view or reply to Farmer A's ticket, nor reply as Admin
        mockMvc.perform(get("/api/v1/farmer/messages/" + ticketId)
                        .header("Authorization", "Bearer " + farmerBToken))
                .andExpect(status().isNotFound());
        mockMvc.perform(post("/api/v1/admin/messages/" + ticketId + "/reply")
                        .header("Authorization", "Bearer " + farmerBToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"message\":\"Unauthorized attempt\"}"))
                .andExpect(status().isForbidden());

        // Farmer A receives reply notification (EN/MR/HI), marks read & unread count becomes 0
        MvcResult fnRes = mockMvc.perform(get("/api/v1/notifications")
                        .header("Authorization", "Bearer " + reloginToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount", greaterThanOrEqualTo(1)))
                .andExpect(jsonPath("$.notifications[0].titleMr").isNotEmpty())
                .andExpect(jsonPath("$.notifications[0].titleHi").isNotEmpty())
                .andReturn();
        long notifId = objectMapper.readTree(fnRes.getResponse().getContentAsString()).get("notifications").get(0).get("id").asLong();

        // Farmer B cannot mark Farmer A's notification read
        mockMvc.perform(put("/api/v1/notifications/" + notifId + "/read")
                        .header("Authorization", "Bearer " + farmerBToken))
                .andExpect(status().isNotFound());

        mockMvc.perform(put("/api/v1/notifications/" + notifId + "/read")
                        .header("Authorization", "Bearer " + reloginToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.unreadCount").value(0));
    }
}
