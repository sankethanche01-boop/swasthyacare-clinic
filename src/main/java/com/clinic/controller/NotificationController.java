package com.clinic.controller;

import com.clinic.dto.AuthUser;
import com.clinic.dto.NotificationAlert;
import com.clinic.service.AuthService;
import com.clinic.service.NotificationSchedulerService;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Collections;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationSchedulerService schedulerService;

    public NotificationController(NotificationSchedulerService schedulerService) {
        this.schedulerService = schedulerService;
    }

    /**
     * Scopes alerts strictly to the signed-in user so patient names/times are never leaked
     * to guests or unrelated patients.
     */
    @GetMapping
    public List<NotificationAlert> getNotifications(
            @RequestParam(required = false) String email,
            HttpSession session
    ) {
        AuthUser user = (AuthUser) session.getAttribute(AuthService.SESSION_USER_KEY);
        if (user == null) {
            return Collections.emptyList();
        }
        if ("DOCTOR".equalsIgnoreCase(user.getRole())) {
            return schedulerService.getAlertsForDoctor(user.getId());
        }
        // PATIENT sees only their own consultation reminders
        return schedulerService.getAlerts(user.getEmail());
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Map<String, Object>> markRead(@PathVariable Integer id) {
        schedulerService.markAsRead(id);
        return ResponseEntity.ok(Map.of("notificationId", id, "status", "READ"));
    }
}
