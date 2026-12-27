package com.clinic.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Invoice {

    private Integer invoiceId;
    private Integer appointmentId;
    private LocalDateTime issuedAt;
    private BigDecimal amount;
    private String status;

    public Invoice() {
    }

    public Invoice(Integer invoiceId, Integer appointmentId, LocalDateTime issuedAt, BigDecimal amount, String status) {
        this.invoiceId = invoiceId;
        this.appointmentId = appointmentId;
        this.issuedAt = issuedAt;
        this.amount = amount;
        this.status = status;
    }

    public Integer getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(Integer invoiceId) {
        this.invoiceId = invoiceId;
    }

    public Integer getAppointmentId() {
        return appointmentId;
    }

    public void setAppointmentId(Integer appointmentId) {
        this.appointmentId = appointmentId;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    public void setIssuedAt(LocalDateTime issuedAt) {
        this.issuedAt = issuedAt;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getStatus() {
        return status;
    }

    public void setStatus(String status) {
        this.status = status;
    }
}
