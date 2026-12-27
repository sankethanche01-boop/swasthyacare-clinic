package com.clinic.payment;

import com.clinic.dto.PaymentReceipt;
import com.clinic.dto.PaymentRequest;
import com.clinic.exception.PaymentFailedException;
import com.clinic.model.Invoice;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Component
public class CardPaymentGateway implements PaymentGateway {

    private static final Pattern EXPIRY_PATTERN = Pattern.compile("^(0[1-9]|1[0-2])/(\\d{2})$");
    private static final Pattern CVV_PATTERN = Pattern.compile("^\\d{3,4}$");

    @Override
    public String getMethodKey() {
        return "CARD";
    }

    @Override
    public PaymentReceipt processPayment(Invoice invoice, PaymentRequest request) {
        String rawCard = request.getCardNumber() == null ? "" : request.getCardNumber().replaceAll("[\\s-]", "");
        if (!rawCard.matches("^\\d{16}$")) {
            throw new PaymentFailedException("Please enter a valid 16-digit debit or credit card number.");
        }

        String holder = request.getCardHolderName() == null ? "" : request.getCardHolderName().trim();
        if (holder.length() < 2) {
            throw new PaymentFailedException("Please enter the cardholder's name as shown on the card.");
        }

        String expiry = request.getCardExpiry() == null ? "" : request.getCardExpiry().trim();
        Matcher matcher = EXPIRY_PATTERN.matcher(expiry);
        if (!matcher.matches()) {
            throw new PaymentFailedException("Please enter the card expiry date in MM/YY format.");
        }
        int expMonth = Integer.parseInt(matcher.group(1));
        int expYear = 2000 + Integer.parseInt(matcher.group(2));
        if (YearMonth.of(expYear, expMonth).isBefore(YearMonth.now())) {
            throw new PaymentFailedException("This card appears to be expired. Please try another card or UPI.");
        }

        String cvv = request.getCardCvv() == null ? "" : request.getCardCvv().trim();
        if (!CVV_PATTERN.matcher(cvv).matches()) {
            throw new PaymentFailedException("Please enter a valid 3 or 4 digit CVV security code.");
        }

        String last4 = rawCard.substring(rawCard.length() - 4);
        PaymentReceipt receipt = new PaymentReceipt();
        receipt.setInvoiceId(invoice.getInvoiceId());
        receipt.setAppointmentId(invoice.getAppointmentId());
        receipt.setAmount(invoice.getAmount());
        receipt.setPaymentMethod(getMethodKey());
        receipt.setReferenceNumber(PaymentReferenceGenerator.nextReference());
        receipt.setPaymentStatus("PAID");
        receipt.setInvoiceStatus("PAID");
        receipt.setInstrumentSummary("Card ending " + last4 + " (" + holder + ")");
        receipt.setPaidAt(LocalDateTime.now());
        receipt.setMessage("Your card payment succeeded—your consultation slot is confirmed.");
        return receipt;
    }
}
