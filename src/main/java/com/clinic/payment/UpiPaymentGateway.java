package com.clinic.payment;

import com.clinic.dto.PaymentReceipt;
import com.clinic.dto.PaymentRequest;
import com.clinic.exception.PaymentFailedException;
import com.clinic.model.Invoice;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.regex.Pattern;

@Component
public class UpiPaymentGateway implements PaymentGateway {

    private static final Pattern UPI_PATTERN =
            Pattern.compile("^[a-zA-Z0-9._-]{2,64}@[a-zA-Z]{2,32}$");

    @Override
    public String getMethodKey() {
        return "UPI";
    }

    @Override
    public PaymentReceipt processPayment(Invoice invoice, PaymentRequest request) {
        String upiId = request.getUpiId() == null ? "" : request.getUpiId().trim().toLowerCase();
        if (!UPI_PATTERN.matcher(upiId).matches()) {
            throw new PaymentFailedException(
                    "Please enter a valid UPI ID (for example, name@okaxis or mobile@ybl)."
            );
        }

        PaymentReceipt receipt = new PaymentReceipt();
        receipt.setInvoiceId(invoice.getInvoiceId());
        receipt.setAppointmentId(invoice.getAppointmentId());
        receipt.setAmount(invoice.getAmount());
        receipt.setPaymentMethod(getMethodKey());
        receipt.setReferenceNumber(PaymentReferenceGenerator.nextReference());
        receipt.setPaymentStatus("PAID");
        receipt.setInvoiceStatus("PAID");
        receipt.setInstrumentSummary(upiId);
        receipt.setPaidAt(LocalDateTime.now());
        receipt.setMessage("Your UPI payment was received—your visit is confirmed, we'll see you soon.");
        return receipt;
    }
}
