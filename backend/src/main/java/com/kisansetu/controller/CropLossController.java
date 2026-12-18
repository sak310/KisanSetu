package com.kisansetu.controller;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.kisansetu.dto.CropLossRequest;
import com.kisansetu.dto.CropLossResponse;
import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.CropLossService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import javax.validation.ConstraintViolation;
import javax.validation.Valid;
import javax.validation.Validator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/v1/crop-loss")
public class CropLossController {

    @Autowired
    private CropLossService cropLossService;

    @Autowired(required = false)
    private Validator validator;

    private final ObjectMapper objectMapper = new ObjectMapper().registerModule(new JavaTimeModule());

    @PostMapping("/apply")
    public ResponseEntity<CropLossResponse> applyForCropLoss(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @Valid @RequestBody CropLossRequest request) {
        CropLossResponse response = cropLossService.submitApplication(userPrincipal.getId(), request);
        return ResponseEntity.ok(response);
    }

    @PostMapping(value = "/apply-multipart", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CropLossResponse> applyForCropLossMultipart(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestPart("application") String applicationJson,
            @RequestPart(value = "damagePhotos", required = false) MultipartFile[] damagePhotos,
            @RequestPart(value = "supportingDocuments", required = false) MultipartFile[] supportingDocuments) throws Exception {
        CropLossRequest request = objectMapper.readValue(applicationJson, CropLossRequest.class);
        if (validator != null) {
            Set<ConstraintViolation<CropLossRequest>> violations = validator.validate(request);
            if (!violations.isEmpty()) {
                String msg = violations.stream().map(ConstraintViolation::getMessage).collect(Collectors.joining("; "));
                throw new com.kisansetu.exception.BadRequestException(msg);
            }
        }
        CropLossResponse response = cropLossService.submitApplicationWithFiles(
                userPrincipal.getId(), request, damagePhotos, supportingDocuments);
        return ResponseEntity.ok(response);
    }

    @GetMapping("/my-applications")
    public ResponseEntity<List<CropLossResponse>> getMyApplications(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        List<CropLossResponse> list = cropLossService.getMyApplications(userPrincipal.getId());
        return ResponseEntity.ok(list);
    }

    @GetMapping("/my-applications/{id}")
    public ResponseEntity<CropLossResponse> getMyApplicationDetail(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        return ResponseEntity.ok(cropLossService.getMyApplicationDetail(userPrincipal.getId(), id));
    }

    @PostMapping(value = "/my-applications/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CropLossResponse> uploadAttachments(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam(defaultValue = "FARMER_FOLLOWUP") String attachmentType,
            @RequestPart("files") MultipartFile[] files) {
        return ResponseEntity.ok(cropLossService.uploadFarmerAttachments(userPrincipal.getId(), id, files, attachmentType));
    }

    @PostMapping(value = "/my-applications/{id}/respond", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<CropLossResponse> respondWithMoreInfo(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestParam(value = "message", required = false) String message,
            @RequestPart(value = "files", required = false) MultipartFile[] files) {
        return ResponseEntity.ok(cropLossService.respondToAdditionalInfoRequest(userPrincipal.getId(), id, message, files));
    }

    @PostMapping(value = "/my-applications/{id}/respond", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<CropLossResponse> respondJson(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @RequestBody Map<String, Object> body) {
        String message = body != null && body.get("message") != null ? String.valueOf(body.get("message")) : "";
        return ResponseEntity.ok(cropLossService.respondToAdditionalInfoRequest(userPrincipal.getId(), id, message, null));
    }

    @GetMapping("/my-applications/{id}/attachments/{attachmentId}")
    public ResponseEntity<byte[]> downloadMyAttachment(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id,
            @PathVariable Long attachmentId) {
        CropLossService.ProtectedAttachmentPayload payload =
                cropLossService.loadFarmerAttachment(userPrincipal.getId(), id, attachmentId);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=\"" + payload.filename.replace("\"", "") + "\"")
                .contentType(MediaType.parseMediaType(payload.contentType))
                .body(payload.bytes);
    }
}
