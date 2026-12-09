package kz.kbtu.ticketing.booking.domain;

import java.util.Objects;

/**
 * The only payment data we keep. Never the card number, CVV or expiry:
 * last 4 digits for display, an HMAC fingerprint, and the provider's reference.
 */
public record PaymentInfo(String cardLast4, String cardFingerprint, String reference) {

    public PaymentInfo {
        Objects.requireNonNull(cardFingerprint, "cardFingerprint");
        Objects.requireNonNull(reference, "reference");
        if (cardLast4 == null || !cardLast4.matches("\\d{4}")) {
            throw new IllegalArgumentException("cardLast4 must be exactly 4 digits");
        }
    }
}
