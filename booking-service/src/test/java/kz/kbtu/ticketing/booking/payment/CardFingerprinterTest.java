package kz.kbtu.ticketing.booking.payment;

import kz.kbtu.ticketing.booking.config.CardProperties;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class CardFingerprinterTest {

    private static final String KEY_A = "a".repeat(32);
    private static final String KEY_B = "b".repeat(32);
    private static final String CARD = "4242 4242 4242 4242";

    private final CardFingerprinter fingerprinter = new CardFingerprinter(new CardProperties(KEY_A));

    @Test
    void sameCardGivesSameFingerprint() {
        assertThat(fingerprinter.fingerprint(CARD))
                .isEqualTo(fingerprinter.fingerprint("4242424242424242")); // spaces do not matter
    }

    @Test
    void differentKeyGivesDifferentFingerprint() {
        var other = new CardFingerprinter(new CardProperties(KEY_B));

        assertThat(other.fingerprint(CARD)).isNotEqualTo(fingerprinter.fingerprint(CARD));
    }

    @Test
    void rawNumberIsNeverReturned() {
        String fingerprint = fingerprinter.fingerprint(CARD);

        assertThat(fingerprint)
                .hasSize(64)
                .matches("[0-9a-f]{64}")
                .doesNotContain("4242424242424242")
                .doesNotContain("4242");
    }
}
