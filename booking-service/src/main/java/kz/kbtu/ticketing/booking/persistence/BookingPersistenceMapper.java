package kz.kbtu.ticketing.booking.persistence;

import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingItem;
import kz.kbtu.ticketing.booking.domain.Money;
import kz.kbtu.ticketing.booking.domain.PaymentInfo;
import org.springframework.stereotype.Component;

import java.util.Currency;

/** Entity <-> domain. Entities stay in this package; the rest of the service only sees Booking. */
@Component
class BookingPersistenceMapper {

    BookingEntity toNewEntity(Booking booking) {
        PaymentInfo payment = booking.getPayment();
        var entity = new BookingEntity(
                booking.getId(), booking.getBuyerId(), booking.getEventId(), booking.getEventStartsAt(),
                booking.getTotal().amount(), booking.getTotal().currency().getCurrencyCode(),
                payment.cardLast4(), payment.cardFingerprint(), payment.reference(),
                booking.getCreatedAt());
        entity.updateState(booking.getStatus(), booking.getPaymentStatus(), booking.getStatusReason());
        for (BookingItem item : booking.getItems()) {
            entity.addItem(new BookingItemEntity(item.seatId(), item.seatLabel(), item.price().amount()));
        }
        return entity;
    }

    Booking toDomain(BookingEntity entity) {
        Currency currency = Currency.getInstance(entity.getCurrency());
        var items = entity.getItems().stream()
                .map(i -> new BookingItem(i.getSeatId(), i.getSeatLabel(), new Money(i.getPriceAmount(), currency)))
                .toList();
        var payment = new PaymentInfo(entity.getCardLast4(), entity.getCardFingerprint(), entity.getPaymentReference());
        return Booking.restore(
                entity.getId(), entity.getBuyerId(), entity.getEventId(), entity.getEventStartsAt(),
                items, payment, entity.getCreatedAt(), entity.getVersion(),
                entity.getStatus(), entity.getPaymentStatus(), entity.getStatusReason());
    }
}
