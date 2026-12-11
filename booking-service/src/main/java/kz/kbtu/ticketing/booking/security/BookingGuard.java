package kz.kbtu.ticketing.booking.security;

import kz.kbtu.ticketing.booking.persistence.BookingPersistenceAdapter;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;

import java.util.UUID;

/**
 * Ownership check for @PreAuthorize("@bookingGuard.isOwner(#id, authentication)").
 * The user id is the JWT subject (authentication.getName()), never something from the request body.
 */
@Component("bookingGuard")
public class BookingGuard {

    private final BookingPersistenceAdapter bookings;

    public BookingGuard(BookingPersistenceAdapter bookings) {
        this.bookings = bookings;
    }

    public boolean isOwner(UUID bookingId, Authentication authentication) {
        if (bookingId == null || authentication == null) {
            return false;
        }
        return bookings.findBuyerId(bookingId)
                .map(buyerId -> buyerId.equals(authentication.getName()))
                // no such booking: let the call through, so the service answers 404 (not a misleading 403)
                .orElse(true);
    }
}
