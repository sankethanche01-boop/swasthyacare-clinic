package com.clinic.payment;

import com.clinic.dto.PaymentReceipt;
import com.clinic.dto.PaymentRequest;
import com.clinic.model.Invoice;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

@Component
public class CashAtClinicGateway implements PaymentGateway {

    @Override
    public String getMethodKey() {
        return "CASH";
    }

    @Override
    public PaymentReceipt processPayment(Invoice invoice, PaymentRequest request) {
        PaymentReceipt receipt = new PaymentReceipt();
        receipt.setInvoiceId(invoice.getInvoiceId());
        receipt.setAppointmentId(invoice.getAppointmentId());
        receipt.setAmount(invoice.getAmount());
        receipt.setPaymentMethod(getMethodKey());
        receipt.setReferenceNumber(PaymentReferenceGenerator.nextReference());
        // Keeps the invoice ready (UNPAID) for reception collection upon arrival
        receipt.setPaymentStatus("PAY_AT_CLINIC");
        receipt.setInvoiceStatus("UNPAID");
        receipt.setInstrumentSummary("Pay at Clinic Reception Desk");
        receipt.setPaidAt(LocalDateTime.now());
        receipt.setMessage(
                "Your slot is confirmed! Please pay ₹" + invoice.getAmount().toPlainString()
                        + " at the reception desk before your consultation."
        );
        return receipt;
    }
}
