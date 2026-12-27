package com.clinic.model;

import java.time.LocalDateTime;

public class TimeSlot {

    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private String label;
    private String status; // AVAILABLE or BOOKED
    private boolean past;
    private boolean bookedByMe;

    public TimeSlot() {
    }

    public TimeSlot(LocalDateTime startTime, LocalDateTime endTime, String label, String status, boolean past) {
        this(startTime, endTime, label, status, past, false);
    }

    public TimeSlot(LocalDateTime startTime, LocalDateTime endTime, String label, String status, boolean past, boolean bookedByMe) {
        this.startTime = startTime;
        this.endTime = endTime;
        this.label = label;
        this.status = status;
        this.past = past;
        this.bookedByMe = bookedByMe;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }

    public String getLabel() {
        return label;
    }

    public void setLabel(String label) {
        this.label = label;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }

    public boolean isPast() {
        return past;
    }

    public void setPast(boolean past) {
        this.past = past;
    }

    public boolean isBookedByMe() {
        return bookedByMe;
    }

    public void setBookedByMe(boolean bookedByMe) {
        this.bookedByMe = bookedByMe;
    }
}
