package com.kisansetu.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.kisansetu.repository.FarmerRepository;
import com.kisansetu.service.AgmarknetCsvImportService;
import com.kisansetu.service.DataGovMarketSyncService;
import com.kisansetu.service.HistoricalDataWarehouseService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.hamcrest.Matchers.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "kisansetu.admin.username=admin",
        "kisansetu.admin.password=KisanTestAdmin@2026",
        "kisansetu.market.sync.startup-enabled=false",
        "kisansetu.market.sync.enabled=false"
})
@AutoConfigureMockMvc
class AdminRoleSecurityTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private FarmerRepository farmerRepository;

    @MockBean
    private HistoricalDataWarehouseService historicalDataWarehouseService;

    @MockBean
    private AgmarknetCsvImportService agmarknetCsvImportService;

    @MockBean
    private DataGovMarketSyncService dataGovMarketSyncService;

    private String loginFarmer(String username, String password) throws Exception {
        String body = "{\"username\":\"" + username + "\",\"password\":\"" + password + "\"}";
        MvcResult res = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("FARMER"))
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    private String loginAdmin() throws Exception {
        String body = "{\"username\":\"admin\",\"password\":\"KisanTestAdmin@2026\"}";
        MvcResult res = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("ADMIN"))
                .andReturn();
        return objectMapper.readTree(res.getResponse().getContentAsString()).get("token").asText();
    }

    @Test
    void enforcesStrictRoleSeparationBetweenFarmerAndAdmin() throws Exception {
        // 1. Unauthenticated access blocked with 401
        mockMvc.perform(get("/api/v1/admin/farmers")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/v1/farmer/profile")).andExpect(status().isUnauthorized());

        // 2. Public farmer signup strictly assigns ROLE_FARMER (extra 'role' ignored, no admin escalation possible)
        String signupPayload = "{"
                + "\"username\":\"secfarmer01\","
                + "\"password\":\"pass1234\","
                + "\"fullName\":\"Security Test Farmer\","
                + "\"mobile\":\"9123456789\","
                + "\"district\":\"Nashik\","
                + "\"taluka\":\"Niphad\","
                + "\"village\":\"Pimpalgaon\","
                + "\"role\":\"ADMIN\""
                + "}";
        MvcResult regRes = mockMvc.perform(post("/api/v1/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(signupPayload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("FARMER"))
                .andReturn();
        String farmerToken = objectMapper.readTree(regRes.getResponse().getContentAsString()).get("token").asText();

        // 3. Farmer cannot authenticate at /auth/admin/login
        mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"secfarmer01\",\"password\":\"pass1234\"}"))
                .andExpect(status().isForbidden());

        // 4. Farmer JWT cannot call any Admin endpoint
        mockMvc.perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/farmers").header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/farmers/export").header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/admin/data/coverage").header("Authorization", "Bearer " + farmerToken))
                .andExpect(status().isForbidden());

        // 5. Admin cannot log in on Farmer login endpoint
        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"admin\",\"password\":\"KisanTestAdmin@2026\"}"))
                .andExpect(status().isForbidden());

        // 6. Admin logs in via /auth/admin/login and cannot call Farmer-only APIs
        String adminToken = loginAdmin();
        mockMvc.perform(get("/api/v1/farmer/profile").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
        mockMvc.perform(get("/api/v1/farm").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isForbidden());
    }

    @Test
    void adminDashboardFarmerManagementStatusToggleAndCsvExportWorkEndToEnd() throws Exception {
        String adminToken = loginAdmin();
        String demoFarmerToken = loginFarmer("farmer", "password123");

        long totalDbFarmers = farmerRepository.count();
        assertTrue(totalDbFarmers >= 1);

        // Dashboard matches actual DB farmer count
        mockMvc.perform(get("/api/v1/admin/dashboard").header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalFarmers").value(totalDbFarmers))
                .andExpect(jsonPath("$.activeFarmers", greaterThanOrEqualTo(1)));

        // Search farmer 'Ramesh' (demo farmer) -> find farmerId
        MvcResult searchRes = mockMvc.perform(get("/api/v1/admin/farmers?search=Ramesh")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content", hasSize(1)))
                .andReturn();
        JsonNode items = objectMapper.readTree(searchRes.getResponse().getContentAsString()).get("content");
        long targetFarmerId = items.get(0).get("farmerId").asLong();

        // View farmer detail & confirm zero password/aadhaarHash leaks
        MvcResult detailRes = mockMvc.perform(get("/api/v1/admin/farmers/" + targetFarmerId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.personal.username").value("farmer"))
                .andExpect(jsonPath("$.farm.soilType").value("Black"))
                .andReturn();
        String detailJson = detailRes.getResponse().getContentAsString();
        assertFalse(detailJson.contains("password123"));
        assertFalse(detailJson.contains("\"password\""));
        assertFalse(detailJson.contains("aadhaarHash"));

        // Deactivate farmer -> farmer JWT immediately rejected & login blocked
        mockMvc.perform(patch("/api/v1/admin/farmers/" + targetFarmerId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":false,\"reason\":\"Verification audit hold\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(get("/api/v1/farmer/profile").header("Authorization", "Bearer " + demoFarmerToken))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"farmer\",\"password\":\"password123\"}"))
                .andExpect(status().isForbidden());

        // Reactivate farmer -> farmer login restored
        mockMvc.perform(patch("/api/v1/admin/farmers/" + targetFarmerId + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"active\":true,\"reason\":\"Re-verified\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(true));

        loginFarmer("farmer", "password123");

        // Export permitted CSV & check no password leaks
        MvcResult csvRes = mockMvc.perform(get("/api/v1/admin/farmers/export")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(header().string("Content-Type", containsString("text/csv")))
                .andReturn();
        String csv = csvRes.getResponse().getContentAsString();
        assertTrue(csv.startsWith("farmer_id,username,full_name"));
        assertTrue(csv.contains("\"farmer\""));
        assertFalse(csv.contains("password123"));

        // Audit logs recorded admin actions
        mockMvc.perform(get("/api/v1/admin/audit-logs?page=0&size=20")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalElements", greaterThanOrEqualTo(4)));
    }
}
