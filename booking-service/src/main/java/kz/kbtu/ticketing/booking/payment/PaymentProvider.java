package kz.kbtu.ticketing.booking.payment;

import kz.kbtu.ticketing.booking.domain.Money;

/**
 * Two-step payment: authorize (reserve money) when the booking is created,
 * capture (take it) after the seats are held. Every call that moves money takes an
 * idempotency key, so a Kafka redelivery or an HTTP retry never charges twice.
 */
public interface PaymentProvider {

    /**
     * Reserves the amount. The card number is used here and then forgotten by the caller.
     * @return the provider's reference for this authorization
     * @throws PaymentRejectedException card is malformed or expired (422)
     */
    String authorize(String cardNumber, Money amount, String idempotencyKey);

    /** Takes the reserved money. Same key twice = charged once. */
    CaptureResult capture(String reference, String idempotencyKey);

    /** Releases the reservation without taking money. Safe to call twice. */
    void voidAuthorization(String reference);

    /**
     * Gives captured money back. Same key twice = refunded once.
     * @throws PaymentUnavailableException provider cannot be reached (503)
     */
    void refund(String reference, Money amount, String idempotencyKey);
}
