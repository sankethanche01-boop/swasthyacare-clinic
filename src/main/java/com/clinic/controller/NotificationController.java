package com.clinic.controller;

import com.clinic.dto.NotificationAlert;
import com.clinic.service.NotificationSchedulerService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationSchedulerService schedulerService;

    public NotificationController(NotificationSchedulerService schedulerService) {
        this.schedulerService = schedulerService;
    }

    @GetMapping
    public List<NotificationAlert> getNotifications(
            @RequestParam(required = false) String email
    ) {
        return schedulerService.getAlerts(email);
    }

    @PostMapping("/{id}/read")
    public ResponseEntity<Map<String, Object>> markRead(@PathVariable Integer id) {
        schedulerService.markAsRead(id);
        return ResponseEntity.ok(Map.of("notificationId", id, "status", "READ"));
    }
}
