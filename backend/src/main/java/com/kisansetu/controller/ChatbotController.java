package com.kisansetu.controller;

import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.AgriculturalChatbotService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/chatbot")
public class ChatbotController {

    @Autowired
    private AgriculturalChatbotService chatbotService;

    @GetMapping("/health")
    public ResponseEntity<Map<String, Object>> getChatbotHealth() {
        return ResponseEntity.ok(chatbotService.getHealthStatus());
    }

    @PostMapping("/ask")
    public ResponseEntity<Map<String, Object>> askExpert(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody Map<String, Object> payload) {
        Long userId = userPrincipal != null ? userPrincipal.getId() : null;
        String question = payload != null && payload.get("message") != null ? String.valueOf(payload.get("message")) : "";
        String crop = payload != null && payload.get("crop") != null ? String.valueOf(payload.get("crop")) : null;
        String district = payload != null && payload.get("district") != null ? String.valueOf(payload.get("district")) : null;
        String lang = payload != null && payload.get("language") != null ? String.valueOf(payload.get("language")) : "en";
        return ResponseEntity.ok(chatbotService.answerFarmerQuestion(userId, question, crop, district, lang));
    }
}
