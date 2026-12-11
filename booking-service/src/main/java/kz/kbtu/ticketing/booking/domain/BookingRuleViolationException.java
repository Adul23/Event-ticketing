package kz.kbtu.ticketing.booking.domain;

import kz.kbtu.ticketing.common.web.BusinessRuleException;

/** The request breaks a business rule (e.g. more than 6 seats). -> 422 through common's ApiExceptionHandler. */
public class BookingRuleViolationException extends BusinessRuleException {

    public BookingRuleViolationException(String message) {
        super(message);
    }
}
