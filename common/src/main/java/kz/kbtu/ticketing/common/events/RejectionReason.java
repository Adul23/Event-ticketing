package kz.kbtu.ticketing.common.events;

/** Why Catalog did not hold the seats. Sent as the enum name. */
public enum RejectionReason {
    /** At least one seat is HELD or SOLD, or the event is not on sale (any more). */
    NOT_AVAILABLE,
    /** The event or at least one seat does not exist, or a seat belongs to another event. */
    NOT_FOUND
}
