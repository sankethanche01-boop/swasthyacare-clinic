package com.clinic.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

public class Notification {

    private Integer notificationId;
    private Integer appointmentId;
    private Integer patientId;
    private String message;
    private LocalDate scheduledDate;
    private String status;
    private LocalDateTime createdAt;

    public Notification() {
    }

    public Notification(
            Integer notificationId,
            Integer appointmentId,
            Integer patientId,
            String message,
            LocalDate scheduledDate,
            String status,
            LocalDateTime createdAt
    ) {
        this.notificationId = notificationId;
        this.appointmentId = appointmentId;
        this.patientId = patientId;
        this.message = message;
        this.scheduledDate = scheduledDate;
        this.status = status;
        this.createdAt = createdAt;
    }

    public Integer getNotificationId() {
        return notificationId;
    }

    public void setNotificationId(Integer notificationId) {
        this.notificationId = notificationId;
    }

    public Integer getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Integer appointmentId) {
        this.appointmentId = appointmentId;
    }

    public Integer getPatientId() {
        return patientId;
    }

    public void setPatientId(Integer patientId) {
        this.patientId = patientId;
    }

    public String getMessage() {
        return message;
    }

    public void setMessage(String message) {
        this.message = message;
    }

    public LocalDate getScheduledDate() {
        return scheduledDate;
    }

    public void setScheduledDate(LocalDate scheduledDate) {
        this.scheduledDate = scheduledDate;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public void setCreatedAt(LocalDateTime createdAt) {
        this.createdAt = createdAt;
    }
}
