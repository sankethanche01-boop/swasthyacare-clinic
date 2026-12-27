package com.clinic.model;

import java.time.LocalDate;

/**
 * Patient entity extending Person (Inheritance + Polymorphism).
 */
public class Patient extends Person {

    private Integer patientId;
    private String street;
    private String city;
    private String state;
    private String postalCode;
    private LocalDate dateOfBirth;

    public Patient() {
        super();
    }

    public Patient(
            Integer patientId,
            String firstName,
            String lastName,
            String street,
            String city,
            String state,
            String postalCode,
            LocalDate dateOfBirth,
            String email,
            String phone
    ) {
        super(firstName, lastName, email, phone);
        this.patientId = patientId;
        this.street = street;
        this.city = city;
        this.state = state;
        this.postalCode = postalCode;
        this.dateOfBirth = dateOfBirth;
    }

    @Override
    public String getRoleSummary() {
        String loc = (city != null && !city.isBlank()) ? " from " + city : "";
        return "Patient: " + getFullName() + loc;
    }

    public Integer getPatientId() {
        return patientId;
    }

    public void setPatientId(Integer patientId) {
        this.patientId = patientId;
    }

    public String getStreet() {
        return street;
    }

    public void setStreet(String street) {
        this.street = street;
    }

    public String getCity() {
        return city;
    }

    public void setCity(String city) {
        this.city = city;
    }

    public String getState() {
        return state;
    }

    public void setState(String state) {
        this.state = state;
    }

    public String getPostalCode() {
        return postalCode;
    }

    public void setPostalCode(String postalCode) {
        this.postalCode = postalCode;
    }

    public LocalDate getDateOfBirth() {
        return dateOfBirth;
    }

    public void setDateOfBirth(LocalDate dateOfBirth) {
        this.dateOfBirth = dateOfBirth;
    }
}
