package com.clinic.payment;

import com.clinic.exception.PaymentFailedException;
import org.springframework.stereotype.Component;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Factory resolving concrete PaymentGateway implementations polymorphically via Spring DI.
 */
@Component
public class PaymentGatewayFactory {

    private final Map<String, PaymentGateway> gateways = new HashMap<>();

    public PaymentGatewayFactory(List<PaymentGateway> gatewayBeans) {
        for (PaymentGateway gateway : gatewayBeans) {
            gateways.put(gateway.getMethodKey().toUpperCase(Locale.ROOT), gateway);
        }
    }

    public PaymentGateway getGateway(String paymentMethod) {
        if (paymentMethod == null || paymentMethod.isBlank()) {
            throw new PaymentFailedException("Please choose a payment option: UPI, Card, or Pay at Clinic.");
        }
        PaymentGateway gateway = gateways.get(paymentMethod.trim().toUpperCase(Locale.ROOT));
        if (gateway == null) {
            throw new PaymentFailedException(
                    "Unsupported payment method '" + paymentMethod + "'. Please choose UPI, CARD, or CASH."
            );
        }
        return gateway;
    }
}
