package kz.kbtu.ticketing.notification.web;

import kz.kbtu.ticketing.notification.application.NotificationNotFoundException;
import kz.kbtu.ticketing.notification.application.NotificationService;
import kz.kbtu.ticketing.notification.domain.Notification;
import kz.kbtu.ticketing.notification.domain.NotificationStateException;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import kz.kbtu.ticketing.notification.persistence.NotificationRepository;
import kz.kbtu.ticketing.notification.security.NotificationGuard;
import kz.kbtu.ticketing.notification.security.SecurityConfig;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.domain.Page;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(NotificationController.class)
@Import({SecurityConfig.class, NotificationGuard.class, NotificationWebMapper.class})
@ActiveProfiles("test")
class NotificationControllerTest {

    private static final String BASE = "/api/v1/notifications";
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    NotificationService service;
    @MockitoBean
    NotificationRepository repository;

    private Notification owned;

    @BeforeEach
    void setUp() {
        owned = Notification.immediate(NotificationType.BOOKING_CONFIRMED, "buyer-1", "buyer@demo.test",
                UUID.randomUUID(), "Confirmed", "Body", NOW);
        owned.recordSuccess("LOG", NOW);
        given(repository.findById(owned.getId())).willReturn(Optional.of(owned));
        given(service.get(owned.getId())).willReturn(owned);
        given(service.search(any(), any(), any(), any(), any())).willReturn(Page.empty());
    }

    private static JwtRequestPostProcessor user(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static JwtRequestPostProcessor customer() {
        return user("buyer-1", "CUSTOMER");
    }

    private static JwtRequestPostProcessor otherCustomer() {
        return user("buyer-2", "CUSTOMER");
    }

    private static JwtRequestPostProcessor organizer() {
        return user("organizer-1", "ORGANIZER");
    }

    private static JwtRequestPostProcessor admin() {
        return user("admin-1", "ADMIN");
    }

    @Nested
    class MyNotifications {

        @Test
        void anonymousGets401() throws Exception {
            mvc.perform(get(BASE)).andExpect(status().isUnauthorized());
        }

        @Test
        void customerSeesOnlyHisOwnRecipientIdComesFromTheToken() throws Exception {
            mvc.perform(get(BASE).param("recipientId", "buyer-2").with(customer()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content").isArray());

            then(service).should().search(eq("buyer-1"), isNull(), isNull(), isNull(), any());
        }

        @Test
        void organizerAndAdminAlsoHaveTheirOwnList() throws Exception {
            mvc.perform(get(BASE).with(organizer())).andExpect(status().isOk());
            mvc.perform(get(BASE).with(admin())).andExpect(status().isOk());
        }

        @Test
        void invalidPageSizeIs400() throws Exception {
            mvc.perform(get(BASE).param("size", "1000").with(customer())).andExpect(status().isBadRequest());
        }

        @Test
        void unknownStatusFilterIs400() throws Exception {
            mvc.perform(get(BASE).param("status", "WHATEVER").with(customer())).andExpect(status().isBadRequest());
        }
    }

    @Nested
    class OneNotification {

        @Test
        void anonymousGets401() throws Exception {
            mvc.perform(get(BASE + "/" + owned.getId())).andExpect(status().isUnauthorized());
        }

        @Test
        void ownerGets200WithDeliveries() throws Exception {
            mvc.perform(get(BASE + "/" + owned.getId()).with(customer()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.status").value("SENT"))
                    .andExpect(jsonPath("$.deliveries[0].outcome").value("SUCCESS"));
        }

        @Test
        void otherCustomerGets403() throws Exception {
            mvc.perform(get(BASE + "/" + owned.getId()).with(otherCustomer())).andExpect(status().isForbidden());
        }

        @Test
        void organizerGets403() throws Exception {
            mvc.perform(get(BASE + "/" + owned.getId()).with(organizer())).andExpect(status().isForbidden());
        }

        @Test
        void adminGets200() throws Exception {
            mvc.perform(get(BASE + "/" + owned.getId()).with(admin())).andExpect(status().isOk());
        }

        @Test
        void unknownIdIs404() throws Exception {
            UUID unknown = UUID.randomUUID();
            given(service.get(unknown)).willThrow(new NotificationNotFoundException(unknown));

            mvc.perform(get(BASE + "/" + unknown).with(customer()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.title").value("Not found"));
        }

        @Test
        void idThatIsNotAUuidIs400() throws Exception {
            mvc.perform(get(BASE + "/not-a-uuid").with(admin())).andExpect(status().isBadRequest());
        }
    }

    @Nested
    class MarkRead {

        @Test
        void anonymousGets401() throws Exception {
            mvc.perform(patch(BASE + "/" + owned.getId() + "/read")).andExpect(status().isUnauthorized());
        }

        @Test
        void ownerGets200() throws Exception {
            given(service.markRead(owned.getId())).willReturn(owned);

            mvc.perform(patch(BASE + "/" + owned.getId() + "/read").with(customer())).andExpect(status().isOk());
        }

        @Test
        void otherCustomerAndEvenAdminGet403() throws Exception {
            mvc.perform(patch(BASE + "/" + owned.getId() + "/read").with(otherCustomer()))
                    .andExpect(status().isForbidden());
            mvc.perform(patch(BASE + "/" + owned.getId() + "/read").with(admin()))
                    .andExpect(status().isForbidden());
        }

        @Test
        void notDeliveredYetIs409() throws Exception {
            given(service.markRead(owned.getId())).willThrow(new NotificationStateException("status is PENDING"));

            mvc.perform(patch(BASE + "/" + owned.getId() + "/read").with(customer()))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    class AdminOnly {

        @Test
        void anonymousGets401Everywhere() throws Exception {
            mvc.perform(get(BASE + "/admin")).andExpect(status().isUnauthorized());
            mvc.perform(get(BASE + "/stats")).andExpect(status().isUnauthorized());
            mvc.perform(post(BASE + "/" + owned.getId() + "/retry")).andExpect(status().isUnauthorized());
        }

        @Test
        void customerGets403Everywhere() throws Exception {
            mvc.perform(get(BASE + "/admin").with(customer())).andExpect(status().isForbidden());
            mvc.perform(get(BASE + "/stats").with(customer())).andExpect(status().isForbidden());
            mvc.perform(post(BASE + "/" + owned.getId() + "/retry").with(customer())).andExpect(status().isForbidden());
        }

        @Test
        void organizerGets403Everywhere() throws Exception {
            mvc.perform(get(BASE + "/admin").with(organizer())).andExpect(status().isForbidden());
            mvc.perform(get(BASE + "/stats").with(organizer())).andExpect(status().isForbidden());
            mvc.perform(post(BASE + "/" + owned.getId() + "/retry").with(organizer())).andExpect(status().isForbidden());
        }

        @Test
        void adminSearchesWithFilters() throws Exception {
            UUID booking = UUID.randomUUID();

            mvc.perform(get(BASE + "/admin").param("recipientId", "buyer-2").param("bookingId", booking.toString())
                            .param("status", "FAILED").with(admin()))
                    .andExpect(status().isOk());

            then(service).should().search(eq("buyer-2"), isNull(), eq(NotificationStatus.FAILED), eq(booking), any());
        }

        @Test
        void adminReadsStats() throws Exception {
            var byStatus = new EnumMap<NotificationStatus, Long>(NotificationStatus.class);
            byStatus.put(NotificationStatus.SENT, 1L);
            var byType = new EnumMap<NotificationType, Long>(NotificationType.class);
            byType.put(NotificationType.BOOKING_CONFIRMED, 1L);
            given(service.stats()).willReturn(new NotificationService.Stats(1, byStatus, byType));

            mvc.perform(get(BASE + "/stats").with(admin()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.total").value(1))
                    .andExpect(jsonPath("$.byStatus.SENT").value(1));
        }

        @Test
        void adminRetriesAFailedNotification() throws Exception {
            given(service.retry(owned.getId())).willReturn(owned);

            mvc.perform(post(BASE + "/" + owned.getId() + "/retry").with(admin()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.attempts").value(1));
        }

        @Test
        void retryOfANotFailedNotificationIs409() throws Exception {
            given(service.retry(owned.getId())).willThrow(new NotificationStateException("status is SENT"));

            mvc.perform(post(BASE + "/" + owned.getId() + "/retry").with(admin()))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.detail").value("status is SENT"));
        }
    }

    @Test
    void correlationIdFromTheGatewayIsEchoed() throws Exception {
        mvc.perform(get(BASE).header(CorrelationIdFilter.HEADER, "abc-123").with(customer()))
                .andExpect(header().string(CorrelationIdFilter.HEADER, "abc-123"));
    }

    @Test
    void correlationIdIsGeneratedWhenMissing() throws Exception {
        mvc.perform(get(BASE).with(customer()))
                .andExpect(header().exists(CorrelationIdFilter.HEADER));
    }

    @Test
    void listContentIsMapped() throws Exception {
        given(service.search(eq("buyer-1"), any(), any(), any(), any()))
                .willReturn(new org.springframework.data.domain.PageImpl<>(List.of(owned)));

        mvc.perform(get(BASE).with(customer()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[0].type").value("BOOKING_CONFIRMED"))
                .andExpect(jsonPath("$.totalElements").value(1));
    }
}
