package com.kisansetu.controller;

import com.kisansetu.security.UserPrincipal;
import com.kisansetu.service.CommunicationService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/notifications")
public class NotificationController {

    @Autowired
    private CommunicationService communicationService;

    @GetMapping
    public ResponseEntity<Map<String, Object>> listMyNotifications(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(communicationService.getNotificationsForUser(userPrincipal.getId()));
    }

    @GetMapping("/unread-count")
    public ResponseEntity<Map<String, Object>> getUnreadCount(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(communicationService.getUnreadCountForUser(userPrincipal.getId()));
    }

    @PutMapping("/{id}/read")
    public ResponseEntity<Map<String, Object>> markRead(
            @AuthenticationPrincipal UserPrincipal userPrincipal,
            @PathVariable Long id) {
        return ResponseEntity.ok(communicationService.markNotificationRead(userPrincipal.getId(), id));
    }

    @PutMapping("/read-all")
    public ResponseEntity<Map<String, Object>> markAllRead(@AuthenticationPrincipal UserPrincipal userPrincipal) {
        return ResponseEntity.ok(communicationService.markAllNotificationsRead(userPrincipal.getId()));
    }
}
