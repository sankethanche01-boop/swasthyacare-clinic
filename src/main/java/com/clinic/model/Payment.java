package com.clinic.model;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public class Payment {

    private Integer paymentId;
    private Integer invoiceId;
    private LocalDateTime paidAt;
    private BigDecimal amount;
    private String paymentMethod;
    private String referenceNumber;

    public Payment() {
    }

    public Payment(
            Integer paymentId,
            Integer invoiceId,
            LocalDateTime paidAt,
            BigDecimal amount,
            String paymentMethod,
            String referenceNumber
    ) {
        this.paymentId = paymentId;
        this.invoiceId = invoiceId;
        this.paidAt = paidAt;
        this.amount = amount;
        this.paymentMethod = paymentMethod;
        this.referenceNumber = referenceNumber;
    }

    public Integer getPaymentId() {
        return paymentId;
    }

    public void setPaymentId(Integer paymentId) {
        this.paymentId = paymentId;
    }

    public Integer getInvoiceId() {
        return invoiceId;
    }

    public void setInvoiceId(Integer invoiceId) {
        this.invoiceId = invoiceId;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public void setPaidAt(LocalDateTime paidAt) {
        this.paidAt = paidAt;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public void setAmount(BigDecimal amount) {
        this.amount = amount;
    }

    public String getPaymentMethod() {
        return paymentMethod;
    }

    public void setPaymentMethod(String paymentMethod) {
        this.paymentMethod = paymentMethod;
    }

    public String getReferenceNumber() {
        return referenceNumber;
    }

    public void setReferenceNumber(String referenceNumber) {
        this.referenceNumber = referenceNumber;
    }
}
