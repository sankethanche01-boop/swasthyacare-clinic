package com.clinic.model;

import java.math.BigDecimal;

public class Medicine {

    private Integer medicineId;
    private String medicineName;
    private String strength;
    private String form;
    private BigDecimal unitPrice;

    public Medicine() {
    }

    public Medicine(Integer medicineId, String medicineName, String strength, String form, BigDecimal unitPrice) {
        this.medicineId = medicineId;
        this.medicineName = medicineName;
        this.strength = strength;
        this.form = form;
        this.unitPrice = unitPrice;
    }

    public Integer getMedicineId() {
        return medicineId;
    }

    public void setMedicineId(Integer medicineId) {
        this.medicineId = medicineId;
    }

    public String getMedicineName() {
        return medicineName;
    }

    public void setMedicineName(String medicineName) {
        this.medicineName = medicineName;
    }

    public String getStrength() {
        return strength;
    }

    public void setStrength(String strength) {
        this.strength = strength;
    }

    public String getForm() {
        return form;
    }

    public void setForm(String form) {
        this.form = form;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public void setUnitPrice(BigDecimal unitPrice) {
        this.unitPrice = unitPrice;
    }
}
