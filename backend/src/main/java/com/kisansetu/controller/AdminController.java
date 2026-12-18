package com.kisansetu.controller;

import com.kisansetu.config.RuntimeLifecycleMonitor;
import com.kisansetu.entity.AdminAuditLog;
import com.kisansetu.entity.MarketSyncStatus;
import com.kisansetu.exception.BadRequestException;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.AdminMonitoringService;
import com.kisansetu.service.AdminService;
import com.kisansetu.service.CropLossService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import javax.servlet.http.HttpServletRequest;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    @Autowired
    private AdminService adminService;

    @Autowired(required = false)
    private RuntimeLifecycleMonitor runtimeLifecycleMonitor;

    @Autowired
    private com.kisansetu.service.CommunicationService communicationService;

    @Autowired
    private CropLossService cropLossService;

    @Autowired
    private AdminMonitoringService adminMonitoringService;

    @GetMapping("/dashboard")
    public ResponseEntity<Map<String, Object>> getDashboardStats(
            @RequestParam(defaultValue = "ALL") String accountScope) {
        return ResponseEntity.ok(adminService.getDashboardStats(accountScope));
    }

    @GetMapping("/farmers")
    public ResponseEntity<Map<String, Object>> listFarmers(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false) String crop,
            @RequestParam(defaultValue = "ALL") String accountType,
            @RequestParam(required = false, defaultValue = "createdAt") String sortBy,
            @RequestParam(required = false, defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ResponseEntity.ok(adminService.listFarmers(
                search, state, district, status, crop, accountType, sortBy, sortDir, page, size));
    }

    @GetMapping("/crop-statistics")
    public ResponseEntity<Map<String, Object>> getAdminCropStatistics(
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String season,
            @RequestParam(required = false) Integer year,
            @RequestParam(defaultValue = "ACTIVE_GROWING") String cropStatus,
            @RequestParam(defaultValue = "ALL") String accountScope) {
        return ResponseEntity.ok(adminMonitoringService.getAdminCropStatistics(
                crop, district, season, year, cropStatus, accountScope));
    }

    @GetMapping("/supply-chain/overview")
    public ResponseEntity<Map<String, Object>> getAdminSupplyChainOverview(
            @RequestParam(defaultValue = "Onion") String crop,
            @RequestParam(defaultValue = "Pune") String district,
            @RequestParam(defaultValue = "GENUINE") String accountScope) {
        return ResponseEntity.ok(adminMonitoringService.getAdminSupplyChainOverview(crop, district, accountScope));
    }

    @GetMapping("/farmers/{farmerId}")
    public ResponseEntity<Map<String, Object>> getFarmerDetail(
            @PathVariable Long farmerId,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(adminService.getFarmerDetail(farmerId, admin, ip));
    }

    @GetMapping("/farmers/{farmerId}/photo")
    public ResponseEntity<byte[]> getFarmerProfilePhoto(@PathVariable Long farmerId) {
        com.kisansetu.service.FarmerService.ProtectedPhotoPayload payload = adminService.getFarmerProfilePhotoForAdmin(farmerId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType(payload.contentType))
                .body(payload.bytes);
    }

    @GetMapping("/farmers/{farmerId}/diseases/image/{analysisId}")
    public ResponseEntity<byte[]> getFarmerDiseaseImage(
            @PathVariable Long farmerId,
            @PathVariable Long analysisId) {
        com.kisansetu.service.PlantDiseaseService.ProtectedImagePayload payload = adminService.getFarmerDiseaseImageForAdmin(farmerId, analysisId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CACHE_CONTROL, "no-store")
                .contentType(MediaType.parseMediaType(payload.contentType))
                .body(payload.bytes);
    }

    @PatchMapping("/farmers/{farmerId}/status")
    public ResponseEntity<Map<String, Object>> updateFarmerStatus(
            @PathVariable Long farmerId,
            @RequestBody Map<String, Object> payload,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        if (payload == null || !(payload.get("active") instanceof Boolean)) {
            throw new BadRequestException("Request body must include boolean field 'active'.");
        }
        boolean active = (Boolean) payload.get("active");
        String reason = payload.get("reason") != null ? String.valueOf(payload.get("reason")) : null;
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(adminService.updateFarmerStatus(farmerId, active, reason, admin, ip));
    }

    @GetMapping("/farmers/export")
    public ResponseEntity<String> exportFarmersCsv(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String state,
            @RequestParam(required = false) String district,
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        String ip = request != null ? request.getRemoteAddr() : null;
        String csv = adminService.exportPermittedFarmersCsv(search, state, district, status, admin, ip);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"kisansetu_farmers_export.csv\"")
                .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                .body(csv);
    }

    @GetMapping("/monitoring/market-api")
    public ResponseEntity<Map<String, Object>> getMarketApiMonitor() {
        return ResponseEntity.ok(adminService.getMarketApiMonitoring());
    }

    @PostMapping("/monitoring/market-api/sync")
    public ResponseEntity<MarketSyncStatus> triggerAdminMarketSync(
            @RequestParam(required = false, defaultValue = "Maharashtra") String state,
            @RequestParam(required = false) String district,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(adminService.triggerAdminMarketSync(state, district, admin, ip));
    }

    @GetMapping("/monitoring/ml")
    public ResponseEntity<Map<String, Object>> getMlMonitoring() {
        return ResponseEntity.ok(adminService.getMlModelMonitoring());
    }

    @PostMapping("/ml/train")
    public ResponseEntity<Map<String, Object>> triggerMlTraining(
            @RequestBody(required = false) Map<String, Object> payload,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        boolean refreshWeather = payload != null && Boolean.TRUE.equals(payload.get("refreshWeather"));
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(adminService.triggerMlTraining(refreshWeather, admin, ip));
    }

    @GetMapping("/ml/train/status")
    public ResponseEntity<Map<String, Object>> getMlTrainingStatus() {
        return ResponseEntity.ok(adminService.getMlTrainingStatus());
    }

    @GetMapping("/ml/coverage")
    public ResponseEntity<Map<String, Object>> getMlDataCoverage() {
        return ResponseEntity.ok(adminService.getMlDataCoverage());
    }

    @GetMapping("/analytics")
    public ResponseEntity<Map<String, Object>> getSystemAnalytics() {
        return ResponseEntity.ok(adminService.getSystemAnalytics());
    }

    @GetMapping("/diagnostics/runtime")
    public ResponseEntity<Map<String, Object>> getRuntimeDiagnostics() {
        return ResponseEntity.ok(runtimeLifecycleMonitor != null
                ? runtimeLifecycleMonitor.getRuntimeDiagnostics()
                : java.util.Collections.singletonMap("status", "UNAVAILABLE"));
    }

    @GetMapping("/messages")
    public ResponseEntity<Map<String, Object>> listFarmerMessages(
            @RequestParam(required = false) String search,
            @RequestParam(required = false, defaultValue = "ALL") String category,
            @RequestParam(required = false, defaultValue = "ALL") String status,
            @RequestParam(required = false) String fromDate,
            @RequestParam(required = false) String toDate,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(communicationService.listAdminTickets(search, category, status, fromDate, toDate, page, size));
    }

    @GetMapping("/messages/{ticketId}")
    public ResponseEntity<Map<String, Object>> getFarmerMessageDetail(@PathVariable Long ticketId) {
        return ResponseEntity.ok(communicationService.getAdminTicketDetail(ticketId));
    }

    @PostMapping("/messages/{ticketId}/reply")
    public ResponseEntity<Map<String, Object>> replyFarmerMessage(
            @PathVariable Long ticketId,
            @RequestBody Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        String message = payload != null ? payload.get("message") : null;
        String status = payload != null ? payload.get("status") : null;
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(communicationService.replyAsAdmin(admin, ticketId, message, status, ip));
    }

    @PatchMapping("/messages/{ticketId}/status")
    public ResponseEntity<Map<String, Object>> updateFarmerMessageStatus(
            @PathVariable Long ticketId,
            @RequestBody Map<String, String> payload,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        String status = payload != null ? payload.get("status") : null;
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(communicationService.updateTicketStatusAsAdmin(admin, ticketId, status, ip));
    }

    @GetMapping("/crop-loss")
    public ResponseEntity<Map<String, Object>> listCropLossApplications(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String district,
            @RequestParam(required = false) String crop,
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "createdAt") String sortBy,
            @RequestParam(defaultValue = "desc") String sortDir,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "12") int size) {
        return ResponseEntity.ok(cropLossService.listApplicationsForAdmin(
                search, district, crop, status, sortBy, sortDir, page, size));
    }

    @GetMapping("/crop-loss/{id}")
    public ResponseEntity<Map<String, Object>> getCropLossApplicationDetail(@PathVariable Long id) {
        return ResponseEntity.ok(cropLossService.getAdminApplicationDetail(id));
    }

    @GetMapping("/crop-loss/{id}/attachments/{attachmentId}")
    public ResponseEntity<byte[]> downloadCropLossAttachment(
            @PathVariable Long id,
            @PathVariable Long attachmentId) {
        CropLossService.ProtectedAttachmentPayload payload = cropLossService.loadAdminAttachment(id, attachmentId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.filename.replace("\"", "") + "\"")
                .contentType(MediaType.parseMediaType(payload.contentType))
                .body(payload.bytes);
    }

    @PatchMapping("/crop-loss/{id}/review")
    public ResponseEntity<com.kisansetu.dto.CropLossResponse> reviewCropLossApplication(
            @PathVariable Long id,
            @RequestBody Map<String, Object> payload,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        String status = payload != null && payload.get("status") != null ? String.valueOf(payload.get("status")) : null;
        String adminRemarks = payload != null && payload.get("adminRemarks") != null ? String.valueOf(payload.get("adminRemarks")) : null;
        String additionalInfoRequested = payload != null && payload.get("additionalInfoRequested") != null
                ? String.valueOf(payload.get("additionalInfoRequested")) : null;
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(cropLossService.reviewApplicationAsAdmin(
                id, status, adminRemarks, additionalInfoRequested, admin, ip));
    }

    @PostMapping("/crop-loss/{id}/recommend-scheme")
    public ResponseEntity<com.kisansetu.dto.CropLossResponse> recommendSchemeForCropLoss(
            @PathVariable Long id,
            @RequestBody Map<String, Object> payload,
            @AuthenticationPrincipal UserPrincipal admin,
            HttpServletRequest request) {
        Long schemeId = null;
        if (payload != null && payload.get("schemeId") != null && !String.valueOf(payload.get("schemeId")).trim().isEmpty()) {
            schemeId = Long.valueOf(String.valueOf(payload.get("schemeId")));
        }
        String customSchemeKey = payload != null && payload.get("customSchemeKey") != null ? String.valueOf(payload.get("customSchemeKey")) : null;
        String eligibilityStatus = payload != null && payload.get("eligibilityStatus") != null ? String.valueOf(payload.get("eligibilityStatus")) : null;
        String adminNote = payload != null && payload.get("adminNote") != null ? String.valueOf(payload.get("adminNote")) : null;
        String instructions = payload != null && payload.get("applicationInstructions") != null ? String.valueOf(payload.get("applicationInstructions")) : null;
        Boolean markRec = (payload != null && payload.get("markRecommendedStatus") != null)
                ? Boolean.valueOf(String.valueOf(payload.get("markRecommendedStatus"))) : Boolean.TRUE;
        String ip = request != null ? request.getRemoteAddr() : null;
        return ResponseEntity.ok(cropLossService.recommendSchemeAsAdmin(
                id, schemeId, customSchemeKey, eligibilityStatus, adminNote, instructions, markRec, admin, ip));
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<Page<AdminAuditLog>> getAuditLogs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "15") int size) {
        return ResponseEntity.ok(adminService.getAuditLogs(page, size));
    }
}
