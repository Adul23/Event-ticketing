package kz.kbtu.ticketing.booking.web;

import kz.kbtu.ticketing.booking.application.BookingNotFoundException;
import kz.kbtu.ticketing.booking.application.BookingService;
import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingItem;
import kz.kbtu.ticketing.booking.domain.BookingRuleViolationException;
import kz.kbtu.ticketing.booking.domain.BookingStateConflictException;
import kz.kbtu.ticketing.booking.domain.Money;
import kz.kbtu.ticketing.booking.domain.PaymentInfo;
import kz.kbtu.ticketing.booking.payment.PaymentUnavailableException;
import kz.kbtu.ticketing.booking.security.BookingGuard;
import kz.kbtu.ticketing.booking.security.SecurityConfig;
import kz.kbtu.ticketing.common.web.ApiExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * HTTP behaviour: statuses, JSON, error mapping. Access rules (401/403) are in BookingSecurityTest,
 * so here the ownership guard is a mock that always says "owner".
 */
@WebMvcTest(BookingController.class)
@Import({SecurityConfig.class, BookingWebMapper.class, ApiExceptionHandler.class})
@ActiveProfiles("test")
class BookingControllerTest {

    private static final String BODY = """
            {"eventId": 7, "seatIds": [1, 2], "cardNumber": "4242 4242 4242 4242"}
            """;

    @Autowired MockMvc mvc;
    @MockitoBean BookingService service;
    @MockitoBean(name = "bookingGuard") BookingGuard bookingGuard;

    @BeforeEach
    void everyoneOwnsTheBooking() {
        given(bookingGuard.isOwner(any(), any())).willReturn(true);
    }

    private static RequestPostProcessor customer(String sub) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_CUSTOMER"));
    }

    private static Booking booking() {
        return Booking.create(UUID.randomUUID(), "customer-1", 7L, Instant.now().plus(Duration.ofDays(5)),
                List.of(new BookingItem(1L, "A-1", Money.of("15000", "KZT"))),
                new PaymentInfo("4242", "f".repeat(64), "stub-ref"), Instant.now());
    }

    @Test
    void createReturns202WithLocationAndTakesBuyerFromToken() throws Exception {
        // given
        Booking booking = booking();
        given(service.create(eq("customer-1"), eq(7L), eq(List.of(1L, 2L)), anyString())).willReturn(booking);

        // when / then: a "buyerId" in the body is ignored
        mvc.perform(post("/api/v1/bookings").with(customer("customer-1"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(BODY.replace("{", "{\"buyerId\": \"someone-else\", ")))
                .andExpect(status().isAccepted())
                .andExpect(header().string("Location", "/api/v1/bookings/" + booking.getId()))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.cardNumber").doesNotExist());
        then(service).should().create(eq("customer-1"), eq(7L), eq(List.of(1L, 2L)), anyString());
    }

    @Test
    void invalidBodyIs400ProblemDetail() throws Exception {
        mvc.perform(post("/api/v1/bookings").with(customer("c"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"eventId\": 7, \"seatIds\": [], \"cardNumber\": \"abc\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE));
    }

    @Test
    void businessRuleIs422() throws Exception {
        given(service.create(anyString(), any(), any(), anyString()))
                .willThrow(new BookingRuleViolationException("A booking can have at most 6 seats, got 7"));

        mvc.perform(post("/api/v1/bookings").with(customer("c"))
                        .contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.detail").value("A booking can have at most 6 seats, got 7"));
    }

    @Test
    void withoutTokenIs401() throws Exception {
        mvc.perform(post("/api/v1/bookings").contentType(MediaType.APPLICATION_JSON).content(BODY))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void unknownBookingIs404() throws Exception {
        UUID id = UUID.randomUUID();
        given(service.get(id)).willThrow(new BookingNotFoundException(id));

        mvc.perform(get("/api/v1/bookings/{id}", id).with(jwt()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404));
    }

    @Test
    void idThatIsNotAUuidIs400() throws Exception {
        mvc.perform(get("/api/v1/bookings/not-a-uuid").with(jwt()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cancelTooLateIs409() throws Exception {
        UUID id = UUID.randomUUID();
        given(service.cancel(id)).willThrow(new BookingStateConflictException("only until ... (24 h before the event starts)"));

        mvc.perform(post("/api/v1/bookings/{id}/cancel", id).with(jwt()))
                .andExpect(status().isConflict());
    }

    @Test
    void refundUnavailableIs503WithRetryAfter() throws Exception {
        UUID id = UUID.randomUUID();
        given(service.cancel(id)).willThrow(new PaymentUnavailableException("provider down"));

        mvc.perform(post("/api/v1/bookings/{id}/cancel", id).with(jwt()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().exists("Retry-After"));
    }

    @Test
    void myBookingsUsesTokenSubjectAndReturnsPage() throws Exception {
        given(service.search(eq("customer-1"), isNull(), isNull(), any(Pageable.class)))
                .willReturn(new PageImpl<>(List.of(booking())));

        mvc.perform(get("/api/v1/bookings").with(jwt().jwt(j -> j.subject("customer-1"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].buyerId").value("customer-1"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    void pageSizeOver100Is400() throws Exception {
        mvc.perform(get("/api/v1/bookings").param("size", "1000").with(jwt()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void paymentShowsOnlyMaskedCard() throws Exception {
        Booking booking = booking();
        given(service.get(booking.getId())).willReturn(booking);

        mvc.perform(get("/api/v1/bookings/{id}/payment", booking.getId()).with(jwt()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.card").value("**** 4242"))
                .andExpect(jsonPath("$.status").value("AUTHORIZED"))
                .andExpect(jsonPath("$.cardFingerprint").doesNotExist());
    }
}
