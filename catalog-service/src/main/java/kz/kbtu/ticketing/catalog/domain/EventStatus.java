package kz.kbtu.ticketing.catalog.domain;

/**
 * DRAFT -> ON_SALE <-> CLOSED. A DRAFT is only visible to its organizer and ADMIN.
 * Once on sale an event never goes back to DRAFT: seats may already be sold.
 */
public enum EventStatus {
    DRAFT,
    ON_SALE,
    CLOSED;

    public boolean canChangeTo(EventStatus target) {
        return switch (this) {
            case DRAFT -> target == ON_SALE;
            case ON_SALE -> target == CLOSED;
            case CLOSED -> target == ON_SALE;
        };
    }
}
