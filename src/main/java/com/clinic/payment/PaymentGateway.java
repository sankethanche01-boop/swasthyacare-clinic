package com.clinic.payment;

import com.clinic.dto.PaymentReceipt;
import com.clinic.dto.PaymentRequest;
import com.clinic.model.Invoice;

/**
 * Polymorphic payment gateway contract.
 * Implemented by UpiPaymentGateway, CardPaymentGateway, and CashAtClinicGateway.
 */
public interface PaymentGateway {

    /**
     * Canonical method identifier (e.g., "UPI", "CARD", "CASH").
     */
    String getMethodKey();

    /**
     * Validates the payment request and produces a receipt for the given invoice.
     */
    PaymentReceipt processPayment(Invoice invoice, PaymentRequest request);
}
