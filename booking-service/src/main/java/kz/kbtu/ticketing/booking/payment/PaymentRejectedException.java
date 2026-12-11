package kz.kbtu.ticketing.booking.payment;

import kz.kbtu.ticketing.common.web.BusinessRuleException;

/** The card cannot be used (malformed, expired). -> 422 through common's ApiExceptionHandler; no booking is created. */
public class PaymentRejectedException extends BusinessRuleException {

    public PaymentRejectedException(String message) {
        super(message);
    }
}
