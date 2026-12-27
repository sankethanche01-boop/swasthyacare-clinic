package com.clinic;

import com.clinic.dto.PaymentReceipt;
import com.clinic.dto.PaymentRequest;
import com.clinic.exception.PaymentFailedException;
import com.clinic.model.Invoice;
import com.clinic.payment.CardPaymentGateway;
import com.clinic.payment.CashAtClinicGateway;
import com.clinic.payment.PaymentGatewayFactory;
import com.clinic.payment.UpiPaymentGateway;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaymentGatewayFactoryTest {

    private final PaymentGatewayFactory factory = new PaymentGatewayFactory(List.of(
            new UpiPaymentGateway(),
            new CardPaymentGateway(),
            new CashAtClinicGateway()
    ));

    private Invoice sampleInvoice() {
        return new Invoice(10, 42, LocalDateTime.now(), new BigDecimal("650.00"), "UNPAID");
    }

    @Test
    void upiPaymentProducesPaidReceipt() {
        PaymentRequest req = new PaymentRequest();
        req.setInvoiceId(10);
        req.setPaymentMethod("UPI");
        req.setUpiId("priya@okaxis");

        PaymentReceipt receipt = factory.getGateway("UPI").processPayment(sampleInvoice(), req);
        assertEquals("PAID", receipt.getInvoiceStatus());
        assertTrue(receipt.getReferenceNumber().startsWith("PAY-2026-"));
    }

    @Test
    void invalidUpiIsRejected() {
        PaymentRequest req = new PaymentRequest();
        req.setInvoiceId(10);
        req.setPaymentMethod("UPI");
        req.setUpiId("not-a-upi-id");

        assertThrows(PaymentFailedException.class,
                () -> factory.getGateway("UPI").processPayment(sampleInvoice(), req));
    }

    @Test
    void cardPaymentProducesPaidReceipt() {
        PaymentRequest req = new PaymentRequest();
        req.setInvoiceId(10);
        req.setPaymentMethod("CARD");
        req.setCardNumber("4111 1111 1111 1111");
        req.setCardHolderName("Priya Deshpande");
        req.setCardExpiry("12/29");
        req.setCardCvv("123");

        PaymentReceipt receipt = factory.getGateway("card").processPayment(sampleInvoice(), req);
        assertEquals("PAID", receipt.getInvoiceStatus());
        assertEquals("CARD", receipt.getPaymentMethod());
    }

    @Test
    void cashAtClinicKeepsInvoiceUnpaidForReception() {
        PaymentRequest req = new PaymentRequest();
        req.setInvoiceId(10);
        req.setPaymentMethod("CASH");

        PaymentReceipt receipt = factory.getGateway("CASH").processPayment(sampleInvoice(), req);
        assertEquals("UNPAID", receipt.getInvoiceStatus());
        assertEquals("PAY_AT_CLINIC", receipt.getPaymentStatus());
    }
}
