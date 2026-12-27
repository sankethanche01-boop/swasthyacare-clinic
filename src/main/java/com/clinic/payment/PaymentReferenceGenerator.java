package com.clinic.payment;

import java.security.SecureRandom;

final class PaymentReferenceGenerator {

    private static final String ALPHABET = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PaymentReferenceGenerator() {
    }

    static String nextReference() {
        StringBuilder sb = new StringBuilder("PAY-2026-");
        for (int i = 0; i < 4; i++) {
            sb.append(ALPHABET.charAt(RANDOM.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}
