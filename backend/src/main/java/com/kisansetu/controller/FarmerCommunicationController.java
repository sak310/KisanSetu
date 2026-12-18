package com.kisansetu.controller;

import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.CommunicationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/v1/farmer/messages")
public class FarmerCommunicationController {

    @Autowired
    private CommunicationService communicationService;

    @GetMapping
    public ResponseEntity<List<Map<String, Object>>> getMyTickets(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(communicationService.getFarmerTickets(userPrincipal.getId()));
    }

    @GetMapping("/{ticketId}")
    public ResponseEntity<Map<String, Object>> getTicketDetail(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long ticketId) {
        return ResponseEntity.ok(communicationService.getFarmerTicketDetail(userPrincipal.getId(), ticketId));
    }

    @PostMapping
    public ResponseEntity<Map<String, Object>> createTicket(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @RequestBody Map<String, String> payload) {
        String subject = payload != null ? payload.get("subject") : null;
        String category = payload != null ? payload.get("category") : null;
        String message = payload != null ? payload.get("message") : null;
        return ResponseEntity.ok(communicationService.createFarmerTicket(userPrincipal.getId(), subject, category, message));
    }

    @PostMapping("/{ticketId}/reply")
    public ResponseEntity<Map<String, Object>> replyToTicket(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long ticketId,
            @RequestBody Map<String, String> payload) {
        String message = payload != null ? payload.get("message") : null;
        return ResponseEntity.ok(communicationService.replyAsFarmer(userPrincipal.getId(), ticketId, message));
    }
}
