package com.clinic.model;

public class Specialty {

    private Integer specialtyId;
    private String specialtyName;
    private String description;

    public Specialty() {
    }

    public Specialty(Integer specialtyId, String specialtyName, String description) {
        this.specialtyId = specialtyId;
        this.specialtyName = specialtyName;
        this.description = description;
    }

    public Integer getSpecialtyId() {
        return specialtyId;
    }

    public void setSpecialtyId(Integer specialtyId) {
        this.specialtyId = specialtyId;
    }

    public String getSpecialtyName() {
        return specialtyName;
    }

    public void setSpecialtyName(String specialtyName) {
        this.specialtyName = specialtyName;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}
