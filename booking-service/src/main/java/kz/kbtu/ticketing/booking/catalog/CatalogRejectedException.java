package kz.kbtu.ticketing.booking.catalog;

import kz.kbtu.ticketing.common.web.BusinessRuleException;

/** Catalog answered a 4xx other than 404 for our request. -> 422 (we never pass catalog's own error on). */
public class CatalogRejectedException extends BusinessRuleException {

    public CatalogRejectedException(String message) {
        super(message);
    }
}
