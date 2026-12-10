package kz.kbtu.ticketing.booking.web;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.web.dto.BookingItemResponse;
import kz.kbtu.ticketing.booking.web.dto.BookingResponse;
import kz.kbtu.ticketing.booking.web.dto.PaymentResponse;
import org.springframework.stereotype.Component;

/** Domain -> response DTO. Controllers never return domain objects or entities. */
@Component
public class BookingWebMapper {

    public BookingResponse toResponse(Booking booking) {
        var items = booking.getItems().stream()
                .map(i -> new BookingItemResponse(i.seatId(), i.seatLabel(), i.price().amount()))
                .toList();
        return new BookingResponse(booking.getId(), booking.getBuyerId(), booking.getEventId(),
                booking.getEventStartsAt(), booking.getStatus(), booking.getStatusReason(),
                booking.getTotal().amount(), booking.getTotal().currency().getCurrencyCode(),
                items, booking.getCreatedAt());
    }

    public PaymentResponse toPaymentResponse(Booking booking) {
        return new PaymentResponse(booking.getId(), booking.getPaymentStatus(),
                "**** " + booking.getPayment().cardLast4(),
                booking.getTotal().amount(), booking.getTotal().currency().getCurrencyCode(),
                booking.getPayment().reference());
    }
}
