package kz.kbtu.ticketing.booking.web;

import kz.kbtu.ticketing.booking.catalog.CatalogUnavailableException;
import kz.kbtu.ticketing.booking.payment.PaymentUnavailableException;
import kz.kbtu.ticketing.common.web.ApiExceptionHandler;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Only what is specific to booking. Everything else goes to common's ApiExceptionHandler:
 * our not-found / rule / conflict exceptions extend common's NotFoundException,
 * BusinessRuleException and ConflictException, and it also handles optimistic locking and all 400s.
 *
 * No exception type is handled by both advices. @Order(HIGHEST_PRECEDENCE) makes the order explicit
 * anyway (common's has no @Order, so it is the lowest). This class does NOT extend
 * ResponseEntityExceptionHandler: if it did, common's auto-configuration would back off
 * (@ConditionalOnMissingBean) and the shared handler would be gone.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class BookingExceptionHandler {

    /** Payment provider down (e.g. a refund): the client may retry later. */
    @ExceptionHandler(PaymentUnavailableException.class)
    ResponseEntity<ProblemDetail> paymentUnavailable(PaymentUnavailableException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "30")
                .body(ApiExceptionHandler.problem(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable", e.getMessage()));
    }

    /** Catalog down and no cached snapshot. 10 s = how long the circuit breaker stays OPEN. */
    @ExceptionHandler(CatalogUnavailableException.class)
    ResponseEntity<ProblemDetail> catalogUnavailable(CatalogUnavailableException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "10")
                .body(ApiExceptionHandler.problem(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable",
                        "Catalog is unavailable, please retry later"));
    }
}
