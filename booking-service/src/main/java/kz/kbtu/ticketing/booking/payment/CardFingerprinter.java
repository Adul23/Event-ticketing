package kz.kbtu.ticketing.booking.payment;

import kz.kbtu.ticketing.booking.config.CardProperties;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.HexFormat;

/**
 * HMAC-SHA256(cardNumber) as 64 hex chars. Lets us recognise the same card again
 * without storing it. Keyed on purpose: there are so few card numbers that a plain
 * SHA-256 could be reversed by trying them all; without the key that is impossible.
 */
@Component
public class CardFingerprinter {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    public CardFingerprinter(CardProperties properties) {
        this.key = new SecretKeySpec(properties.hmacKey().getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    public String fingerprint(String cardNumber) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM); // Mac is not thread-safe, so one per call
            mac.init(key);
            byte[] hash = mac.doFinal(CardNumbers.digitsOnly(cardNumber).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 is not available", e);
        }
    }
}
