package kz.kbtu.ticketing.catalog.web;

import kz.kbtu.ticketing.catalog.application.Actor;
import kz.kbtu.ticketing.catalog.application.EventNotFoundException;
import kz.kbtu.ticketing.catalog.application.EventService;
import kz.kbtu.ticketing.catalog.config.ClockConfig;
import kz.kbtu.ticketing.catalog.security.SecurityConfig;
import kz.kbtu.ticketing.catalog.support.TestData;
import kz.kbtu.ticketing.common.web.ApiExceptionHandler;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(EventController.class)
@Import({SecurityConfig.class, ApiExceptionHandler.class, ClockConfig.class})
@ActiveProfiles("test")
class EventControllerTest {

    private static final String VALID_EVENT = """
            {"title":"Concert","venue":"Hall","startsAt":"2099-01-01T18:00:00Z","currency":"KZT",
             "seats":[{"label":"A-1","price":15000.00}]}
            """;

    @Autowired
    MockMvc mvc;

    @MockitoBean
    EventService events;

    private static RequestPostProcessor as(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority(role));
    }

    @Test
    void eventDetailsArePublicAndMatchTheBookingContract() throws Exception {
        when(events.get(eq(1L), any())).thenReturn(TestData.onSaleEvent(2));

        mvc.perform(get("/api/v1/events/1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.title").value("Concert"))
                .andExpect(jsonPath("$.startsAt").exists())
                .andExpect(jsonPath("$.onSale").value(true))
                .andExpect(jsonPath("$.seats[0].id").value(1))
                .andExpect(jsonPath("$.seats[0].label").value("A-1"))
                .andExpect(jsonPath("$.seats[0].price.amount").value(15000.00))
                .andExpect(jsonPath("$.seats[0].price.currency").value("KZT"))
                .andExpect(jsonPath("$.seats[0].status").value("AVAILABLE"))
                .andExpect(jsonPath("$.seats[0].bookingId").doesNotExist());
    }

    @Test
    void unknownEventIsAProblemDetail404() throws Exception {
        when(events.get(eq(9L), any())).thenThrow(new EventNotFoundException(9L));

        mvc.perform(get("/api/v1/events/9"))
                .andExpect(status().isNotFound())
                .andExpect(header().string("Content-Type", MediaType.APPLICATION_PROBLEM_JSON_VALUE))
                .andExpect(jsonPath("$.detail").value("Event 9 not found"));
    }

    @Test
    void createNeedsAToken() throws Exception {
        mvc.perform(post("/api/v1/events").contentType(MediaType.APPLICATION_JSON).content(VALID_EVENT))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void customerCannotCreate() throws Exception {
        mvc.perform(post("/api/v1/events").with(as("customer-demo-id", "ROLE_CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_EVENT))
                .andExpect(status().isForbidden());
        verify(events, never()).create(any(), any());
    }

    @Test
    void invalidBodyIs400() throws Exception {
        mvc.perform(post("/api/v1/events").with(as("organizer-demo-id", "ROLE_ORGANIZER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"title":"","venue":"Hall","startsAt":"2000-01-01T00:00:00Z","currency":"kzt","seats":[]}
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void organizerCreatesAnEventAsThemselves() throws Exception {
        when(events.create(eq(new Actor("organizer-demo-id", true, false)), any()))
                .thenReturn(TestData.onSaleEvent(1));

        mvc.perform(post("/api/v1/events").with(as("organizer-demo-id", "ROLE_ORGANIZER"))
                        .contentType(MediaType.APPLICATION_JSON).content(VALID_EVENT))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/events/1"));
    }
}
