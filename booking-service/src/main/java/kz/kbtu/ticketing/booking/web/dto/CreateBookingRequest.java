package kz.kbtu.ticketing.booking.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.util.List;

/**
 * Body of POST /api/v1/bookings. No buyer field: the buyer is the JWT subject.
 * No CVV / expiry fields: we never accept them (Jackson ignores unknown fields, so they are never bound).
 * "Max 6 seats" is NOT checked here: it is a business rule, so the domain checks it (422).
 */
public record CreateBookingRequest(
        @NotNull @Positive Long eventId,
        @NotEmpty List<@NotNull @Positive Long> seatIds,
        @Schema(example = "4242 4242 4242 4242")
        @NotBlank @Pattern(regexp = "[0-9 -]{12,23}", message = "must contain only digits, spaces or dashes")
        String cardNumber) {

    /** Never print the card number: logs and exception messages only ever see the last 4 digits. */
    @Override
    public String toString() {
        return "CreateBookingRequest[eventId=" + eventId + ", seatIds=" + seatIds
                + ", cardNumber=" + mask(cardNumber) + "]";
    }

    static String mask(String cardNumber) {
        if (cardNumber == null) {
            return "null";
        }
        String digits = cardNumber.replaceAll("\\D", "");
        String last4 = digits.length() >= 4 ? digits.substring(digits.length() - 4) : "";
        return "**** **** **** " + last4;
    }
}
