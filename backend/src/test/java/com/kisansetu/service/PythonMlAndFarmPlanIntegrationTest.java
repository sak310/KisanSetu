package com.kisansetu.service;

import com.kisansetu.entity.Farm;
import com.kisansetu.entity.Farmer;
import com.kisansetu.entity.User;
import com.kisansetu.repository.FarmRepository;
import com.kisansetu.repository.FarmerRepository;
import com.kisansetu.repository.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import com.fasterxml.jackson.databind.ObjectMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "kisansetu.admin.username=mltestadmin",
        "kisansetu.admin.password=MlAdminTest@2026",
        "kisansetu.market.sync.startup-enabled=false",
        "kisansetu.market.sync.enabled=false",
        "kisansetu.ml.enabled=true"
})
@AutoConfigureMockMvc
class PythonMlAndFarmPlanIntegrationTest {

    @Autowired
    private FarmPlanAggregationService farmPlanAggregationService;

    @Autowired
    private FarmRepository farmRepository;

    @Autowired
    private FarmerRepository farmerRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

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
    void countsOnlyConfirmedActiveCropPlansNeverPreferredCrops() {
        User u1 = new User();
        u1.setUsername("aggfarmer1");
        u1.setPassword(passwordEncoder.encode("Pass@1234"));
        u1.setFullName("Hidden Name One");
        u1.setMobile("9111111111");
        u1.setRole("FARMER");
        u1 = userRepository.save(u1);

        Farmer f1 = new Farmer();
        f1.setUser(u1);
        f1.setDistrict("Satara");
        f1.setTaluka("Karad");
        f1.setVillage("Wadgaon");
        f1.setState("Maharashtra");
        f1 = farmerRepository.save(f1);

        // Draft / unconfirmed farm + preferred crop only: MUST NOT count!
        Farm draft = new Farm();
        draft.setFarmer(f1);
        draft.setFarmName("Draft Farm");
        draft.setLandUnit("ACRE");
        draft.setTotalArea(5.0);
        draft.setCultivatedArea(5.0);
        draft.setPreferredCrops("Turmeric");
        draft.setCurrentCrops("Turmeric");
        draft.setCropPlanConfirmed(false);
        farmRepository.save(draft);

        FarmPlanAggregationService.ConfirmedPlanAggregate before =
                farmPlanAggregationService.getConfirmedDistrictCropPlan("Turmeric", "Satara", null);
        assertEquals(0, before.getConfirmedFarmCount());
        assertEquals(0.0, before.getTotalConfirmedAcres(), 0.01);

        // Now confirm an active crop plan
        draft.setCropPlanConfirmed(true);
        farmRepository.save(draft);

        FarmPlanAggregationService.ConfirmedPlanAggregate after =
                farmPlanAggregationService.getConfirmedDistrictCropPlan("Turmeric", "Satara", null);
        assertEquals(1, after.getConfirmedFarmCount());
        assertEquals(5.0, after.getTotalConfirmedAcres(), 0.01);
    }

    @Test
    void mlClientGracefullyDegradesWhenServiceIsOffline() {
        PythonMlClientService offlineClient = new PythonMlClientService();
        ReflectionTestUtils.setField(offlineClient, "enabled", true);
        ReflectionTestUtils.setField(offlineClient, "serviceUrl", "http://127.0.0.1:59999/api/v1");
        ReflectionTestUtils.setField(offlineClient, "timeoutMs", 800);
        offlineClient.init();

        assertEquals("UNREACHABLE", offlineClient.getHealth().get("status"));
        assertTrue(offlineClient.getModelsSummary().isEmpty());
        assertEquals(Boolean.FALSE, offlineClient.triggerTraining(false).get("accepted"));
    }

    @Test
    void adminOnlyProtectionForMlTrainingAndCoverageEndpoints() throws Exception {
        mockMvc.perform(get("/api/v1/admin/ml/coverage")).andExpect(status().isUnauthorized());
        mockMvc.perform(post("/api/v1/admin/ml/train").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isUnauthorized());

        MvcResult adminRes = mockMvc.perform(post("/api/v1/auth/admin/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"mltestadmin\",\"password\":\"MlAdminTest@2026\"}"))
                .andExpect(status().isOk())
                .andReturn();
        String adminJwt = objectMapper.readTree(adminRes.getResponse().getContentAsString()).get("token").asText();

        mockMvc.perform(get("/api/v1/admin/ml/coverage")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.confirmedFarmerPlans").exists());

        mockMvc.perform(get("/api/v1/admin/ml/train/status")
                        .header("Authorization", "Bearer " + adminJwt))
                .andExpect(status().isOk());
    }
}
