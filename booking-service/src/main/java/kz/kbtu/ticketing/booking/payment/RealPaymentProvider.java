package kz.kbtu.ticketing.booking.payment;

import kz.kbtu.ticketing.booking.domain.Money;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Placeholder for a real gateway (app.payment.provider=real). There is no real provider in
 * this project, so every call answers "unavailable" (503) instead of pretending to work.
 */
@Component
@ConditionalOnProperty(prefix = "app.payment", name = "provider", havingValue = "real")
public class RealPaymentProvider implements PaymentProvider {

    private static final String MESSAGE = "Real payment provider is not configured";

    @Override
    public String authorize(String cardNumber, Money amount, String idempotencyKey) {
        throw new PaymentUnavailableException(MESSAGE);
    }

    @Override
    public CaptureResult capture(String reference, String idempotencyKey) {
        throw new PaymentUnavailableException(MESSAGE);
    }

    @Override
    public void voidAuthorization(String reference) {
        throw new PaymentUnavailableException(MESSAGE);
    }

    @Override
    public void refund(String reference, Money amount, String idempotencyKey) {
        throw new PaymentUnavailableException(MESSAGE);
    }
}
