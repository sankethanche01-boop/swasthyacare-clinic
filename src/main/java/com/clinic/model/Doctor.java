package com.clinic.model;

import java.math.BigDecimal;

/**
 * Doctor entity extending Person (Inheritance + Polymorphism).
 */
public class Doctor extends Person {

    private Integer doctorId;
    private Integer specialtyId;
    private String specialtyName;
    private BigDecimal consultationFee;
    private String roomNumber;
    private String imageUrl;
    private String qualification;
    private Integer experienceYears;
    private String bio;
    private boolean active;

    public Doctor() {
        super();
    }

    public Doctor(
            Integer doctorId,
            String firstName,
            String lastName,
            String phone,
            String email,
            Integer specialtyId,
            String specialtyName,
            BigDecimal consultationFee,
            String roomNumber,
            String imageUrl,
            String qualification,
            Integer experienceYears,
            String bio,
            boolean active
    ) {
        super(firstName, lastName, email, phone);
        this.doctorId = doctorId;
        this.specialtyId = specialtyId;
        this.specialtyName = specialtyName;
        this.consultationFee = consultationFee;
        this.roomNumber = roomNumber;
        this.imageUrl = imageUrl;
        this.qualification = qualification;
        this.experienceYears = experienceYears;
        this.bio = bio;
        this.active = active;
    }

    @Override
    public String getRoleSummary() {
        String spec = specialtyName != null ? specialtyName : "General Specialist";
        String room = roomNumber != null ? roomNumber : "Reception Desk";
        int years = experienceYears != null ? experienceYears : 0;
        return "Dr. " + getFullName() + " — " + spec + " (" + years + " yrs exp, Room " + room + ")";
    }

    public String getDisplayName() {
        return "Dr. " + getFullName();
    }

    public Integer getDoctorId() {
        return doctorId;
    }

    public void setDoctorId(Integer doctorId) {
        this.doctorId = doctorId;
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

    public BigDecimal getConsultationFee() {
        return consultationFee;
    }

    public void setConsultationFee(BigDecimal consultationFee) {
        this.consultationFee = consultationFee;
    }

    public String getRoomNumber() {
        return roomNumber;
    }

    public void setRoomNumber(String roomNumber) {
        this.roomNumber = roomNumber;
    }

    public String getImageUrl() {
        return imageUrl;
    }

    public void setImageUrl(String imageUrl) {
        this.imageUrl = imageUrl;
    }

    public String getQualification() {
        return qualification;
    }

    public void setQualification(String qualification) {
        this.qualification = qualification;
    }

    public Integer getExperienceYears() {
        return experienceYears;
    }

    public void setExperienceYears(Integer experienceYears) {
        this.experienceYears = experienceYears;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public boolean isActive() {
        return active;
    }

    public void setActive(boolean active) {
        this.active = active;
    }
}
