package kz.kbtu.ticketing.booking.payment;

import kz.kbtu.ticketing.booking.domain.Money;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fake provider for dev and the demo (app.payment.provider=stub, the default).
 * Test cards:
 *   4000 0000 0000 0002 - authorize OK, capture DECLINED (compensation demo: seats are HELD first)
 *   4000 0000 0000 0069 - authorize rejected as expired (422, no booking)
 * Memory only: after a restart it forgets what it captured, which is fine for a stub.
 */
@Component
@ConditionalOnProperty(prefix = "app.payment", name = "provider", havingValue = "stub", matchIfMissing = true)
public class StubPaymentProvider implements PaymentProvider {

    static final String DECLINED_AT_CAPTURE_CARD = "4000000000000002";
    static final String EXPIRED_CARD = "4000000000000069";
    private static final String DECLINE_PREFIX = "stub-decline-";

    private final Map<String, String> authorizationsByKey = new ConcurrentHashMap<>();
    private final Set<String> capturedKeys = ConcurrentHashMap.newKeySet();
    private final Set<String> voidedReferences = ConcurrentHashMap.newKeySet();
    private final Set<String> refundedKeys = ConcurrentHashMap.newKeySet();

    @Override
    public String authorize(String cardNumber, Money amount, String idempotencyKey) {
        String digits = CardNumbers.digitsOnly(cardNumber);
        if (!CardNumbers.isWellFormed(digits)) {
            throw new PaymentRejectedException("Card number is not valid");
        }
        if (EXPIRED_CARD.equals(digits)) {
            throw new PaymentRejectedException("Card is expired");
        }
        // The reference remembers "decline later", so the card number itself is not kept.
        String prefix = DECLINED_AT_CAPTURE_CARD.equals(digits) ? DECLINE_PREFIX : "stub-";
        return authorizationsByKey.computeIfAbsent(idempotencyKey, key -> prefix + UUID.randomUUID());
    }

    @Override
    public CaptureResult capture(String reference, String idempotencyKey) {
        if (reference.startsWith(DECLINE_PREFIX) || voidedReferences.contains(reference)) {
            return CaptureResult.DECLINED;
        }
        capturedKeys.add(idempotencyKey); // a Set: the second capture with the same key changes nothing
        return CaptureResult.CAPTURED;
    }

    @Override
    public void voidAuthorization(String reference) {
        voidedReferences.add(reference);
    }

    @Override
    public void refund(String reference, Money amount, String idempotencyKey) {
        refundedKeys.add(idempotencyKey);
    }

    // for tests: how many times money really moved
    int chargeCount() {
        return capturedKeys.size();
    }

    int refundCount() {
        return refundedKeys.size();
    }
}
