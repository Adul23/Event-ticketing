package kz.kbtu.ticketing.catalog.domain;

import kz.kbtu.ticketing.common.web.BusinessRuleException;

/** -> 422: e.g. duplicate seat labels, a status change that is not allowed. */
public class EventRuleException extends BusinessRuleException {

    public EventRuleException(String message) {
        super(message);
    }
}
