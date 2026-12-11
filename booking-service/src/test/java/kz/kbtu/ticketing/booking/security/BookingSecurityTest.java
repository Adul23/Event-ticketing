package kz.kbtu.ticketing.booking.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.MACSigner;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import kz.kbtu.ticketing.booking.application.BookingNotFoundException;
import kz.kbtu.ticketing.booking.application.BookingService;
import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingItem;
import kz.kbtu.ticketing.booking.domain.Money;
import kz.kbtu.ticketing.booking.domain.PaymentInfo;
import kz.kbtu.ticketing.booking.persistence.BookingPersistenceAdapter;
import kz.kbtu.ticketing.booking.web.BookingController;
import kz.kbtu.ticketing.booking.web.BookingWebMapper;
import kz.kbtu.ticketing.common.web.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Who may call what (week 12). Real SecurityConfig, real BookingGuard; only the service and the
 * database adapter are mocks.
 */
@WebMvcTest(BookingController.class)
@Import({SecurityConfig.class, BookingGuard.class, BookingWebMapper.class, ApiExceptionHandler.class})
@ActiveProfiles("test")
class BookingSecurityTest {

    private static final String TEST_SECRET = "test-only-secret-key-at-least-32-bytes-long!!"; // application-test.yml

    @Autowired MockMvc mvc;
    @MockitoBean BookingService service;
    @MockitoBean BookingPersistenceAdapter bookings;   // used by the real BookingGuard

    private final Booking aliceBooking = Booking.create(UUID.randomUUID(), "alice", 7L,
            Instant.now().plus(Duration.ofDays(5)),
            List.of(new BookingItem(1L, "A-1", Money.of("15000", "KZT"))),
            new PaymentInfo("4242", "f".repeat(64), "stub-ref"), Instant.now());

    private static RequestPostProcessor as(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority(role));
    }

    private void aliceBookingExists() {
        given(bookings.findBuyerId(aliceBooking.getId())).willReturn(Optional.of("alice"));
        given(service.get(aliceBooking.getId())).willReturn(aliceBooking);
    }

    // ---- 401 ----

    @Test
    void noTokenIs401() throws Exception {
        mvc.perform(get("/api/v1/bookings")).andExpect(status().isUnauthorized());
    }

    @Test
    void tokenSignedWithAnotherKeyIs401() throws Exception {
        String forged = token("other-secret-key-that-is-also-32-bytes-long!!", "alice", List.of("ROLE_ADMIN"));

        mvc.perform(get("/api/v1/bookings/admin").header("Authorization", "Bearer " + forged))
                .andExpect(status().isUnauthorized());
    }

    // ---- /admin ----

    @Test
    void customerOnAdminIs403() throws Exception {
        mvc.perform(get("/api/v1/bookings/admin").with(as("alice", "ROLE_CUSTOMER")))
                .andExpect(status().isForbidden());
        then(service).should(never()).search(any(), any(), any(), any());
    }

    @Test
    void adminOnAdminIs200() throws Exception {
        given(service.search(any(), any(), any(), any(Pageable.class))).willReturn(Page.empty());

        mvc.perform(get("/api/v1/bookings/admin").with(as("root", "ROLE_ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void realTokenWithRolesClaimIsAcceptedOnAdmin() throws Exception {
        // a token like identity-service issues: HS256, "roles": ["ROLE_ADMIN"] (no extra prefix added)
        given(service.search(any(), any(), any(), any(Pageable.class))).willReturn(Page.empty());
        String token = token(TEST_SECRET, "root", List.of("ROLE_ADMIN"));

        mvc.perform(get("/api/v1/bookings/admin").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    // ---- ownership ----

    @Test
    void ownerReadsOwnBooking() throws Exception {
        aliceBookingExists();

        mvc.perform(get("/api/v1/bookings/{id}", aliceBooking.getId()).with(as("alice", "ROLE_CUSTOMER")))
                .andExpect(status().isOk());
    }

    @Test
    void otherCustomerGets403OnBookingPaymentAndCancel() throws Exception {
        aliceBookingExists();
        UUID id = aliceBooking.getId();

        mvc.perform(get("/api/v1/bookings/{id}", id).with(as("bob", "ROLE_CUSTOMER")))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/bookings/{id}/payment", id).with(as("bob", "ROLE_CUSTOMER")))
                .andExpect(status().isForbidden());
        mvc.perform(post("/api/v1/bookings/{id}/cancel", id).with(as("bob", "ROLE_CUSTOMER")))
                .andExpect(status().isForbidden());
        then(service).should(never()).cancel(any());
    }

    @Test
    void adminReadsAnyBookingButCannotCancelIt() throws Exception {
        aliceBookingExists();
        UUID id = aliceBooking.getId();

        mvc.perform(get("/api/v1/bookings/{id}", id).with(as("root", "ROLE_ADMIN")))
                .andExpect(status().isOk());
        mvc.perform(post("/api/v1/bookings/{id}/cancel", id).with(as("root", "ROLE_ADMIN")))
                .andExpect(status().isForbidden());
    }

    @Test
    void unknownBookingIs404NotA403() throws Exception {
        UUID id = UUID.randomUUID();
        given(bookings.findBuyerId(id)).willReturn(Optional.empty());
        given(service.get(id)).willThrow(new BookingNotFoundException(id));

        mvc.perform(get("/api/v1/bookings/{id}", id).with(as("bob", "ROLE_CUSTOMER")))
                .andExpect(status().isNotFound());
    }

    @Test
    void onlyCustomerMayBook() throws Exception {
        mvc.perform(post("/api/v1/bookings").with(as("org", "ROLE_ORGANIZER"))
                        .contentType("application/json")
                        .content("{\"eventId\": 7, \"seatIds\": [1], \"cardNumber\": \"4242 4242 4242 4242\"}"))
                .andExpect(status().isForbidden());
        then(service).should(never()).create(any(), any(), any(), any());
    }

    private static String token(String secret, String subject, List<String> roles) throws Exception {
        var claims = new JWTClaimsSet.Builder()
                .issuer("identity-service").subject(subject).claim("roles", roles)
                .issueTime(new Date()).expirationTime(Date.from(Instant.now().plus(Duration.ofMinutes(15))))
                .build();
        var jwt = new SignedJWT(new JWSHeader(JWSAlgorithm.HS256), claims);
        jwt.sign(new MACSigner(secret.getBytes(StandardCharsets.UTF_8)));
        return jwt.serialize();
    }
}
