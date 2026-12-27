package com.clinic.dto;

import java.util.ArrayList;
import java.util.List;

public class PrescriptionRequest {

    private Integer appointmentId;
    private String diagnosis;
    private String notes;
    private List<PrescriptionMedicineItem> items = new ArrayList<>();

    public Integer getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Integer appointmentId) {
        this.appointmentId = appointmentId;
    }

    public String getDiagnosis() {
        return diagnosis;
    }

    public void setDiagnosis(String diagnosis) {
        this.diagnosis = diagnosis;
    }

    public String getNotes() {
        return notes;
    }

    public void setNotes(String notes) {
        this.notes = notes;
    }

    public List<PrescriptionMedicineItem> getItems() {
        return items;
    }

    public void setItems(List<PrescriptionMedicineItem> items) {
        this.items = items;
    }
}
