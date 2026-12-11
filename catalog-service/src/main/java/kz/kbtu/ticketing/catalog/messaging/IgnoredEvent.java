package kz.kbtu.ticketing.catalog.messaging;

/** A message type the catalog does not handle (yet). Skipped, not sent to the DLT. */
public record IgnoredEvent(String type) {
}
