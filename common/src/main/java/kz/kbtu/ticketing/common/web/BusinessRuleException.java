package kz.kbtu.ticketing.common.web;

/** -> 422 Unprocessable Entity: the request is well formed but breaks a business rule. */
public class BusinessRuleException extends RuntimeException {

    public BusinessRuleException(String message) {
        super(message);
    }
}
