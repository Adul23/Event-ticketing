package kz.kbtu.ticketing.booking.web;

import kz.kbtu.ticketing.booking.application.BookingNotFoundException;
import kz.kbtu.ticketing.booking.application.EventNotFoundException;
import kz.kbtu.ticketing.booking.domain.BookingRuleViolationException;
import kz.kbtu.ticketing.booking.domain.BookingStateConflictException;
import kz.kbtu.ticketing.booking.payment.PaymentRejectedException;
import kz.kbtu.ticketing.booking.payment.PaymentUnavailableException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * TEMPORARY - replace with the shared @RestControllerAdvice from common (owned by C).
 * Our exceptions -> RFC 7807 ProblemDetail. The parent class already turns Spring's own
 * errors (invalid body, bad UUID, @Min/@Max on params) into 400 ProblemDetails.
 */
@RestControllerAdvice
public class BookingExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler({BookingNotFoundException.class, EventNotFoundException.class})
    ProblemDetail notFound(RuntimeException e) {
        return problem(HttpStatus.NOT_FOUND, "Not found", e.getMessage());
    }

    @ExceptionHandler({BookingRuleViolationException.class, PaymentRejectedException.class})
    ProblemDetail unprocessable(RuntimeException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule violated", e.getMessage());
    }

    @ExceptionHandler(BookingStateConflictException.class)
    ProblemDetail conflict(BookingStateConflictException e) {
        return problem(HttpStatus.CONFLICT, "Conflict", e.getMessage());
    }

    @ExceptionHandler(ObjectOptimisticLockingFailureException.class)
    ProblemDetail concurrentChange(ObjectOptimisticLockingFailureException e) {
        return problem(HttpStatus.CONFLICT, "Conflict", "The booking was changed at the same time, please retry");
    }

    @ExceptionHandler(PaymentUnavailableException.class)
    ResponseEntity<ProblemDetail> unavailable(PaymentUnavailableException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .header(HttpHeaders.RETRY_AFTER, "30")
                .body(problem(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable", e.getMessage()));
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
