package kz.kbtu.ticketing.identity.web;

import kz.kbtu.ticketing.identity.application.UserNotFoundException;
import kz.kbtu.ticketing.identity.application.UserService;
import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.domain.Role;
import kz.kbtu.ticketing.identity.security.ResourceServerConfig;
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
import java.util.EnumSet;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Only the resource-server half is needed: ownership here is "the subject itself", no bean to mock. */
@WebMvcTest(UserController.class)
@Import({ResourceServerConfig.class, IdentityExceptionHandler.class, IdentityWebMapper.class})
@ActiveProfiles("test")
class UserControllerTest {

    private static final String BASE = "/api/v1/users";
    private static final Instant NOW = Instant.parse("2026-12-10T10:00:00Z");

    @Autowired
    MockMvc mvc;

    @MockitoBean
    UserService service;

    private AppUser customer;

    @BeforeEach
    void setUp() {
        customer = AppUser.register("customer-1", "buyer@demo.test", "{bcrypt}hash", NOW);
    }

    private static JwtRequestPostProcessor user(String sub, String role) {
        return jwt().jwt(j -> j.subject(sub)).authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }

    private static JwtRequestPostProcessor customerToken() {
        return user("customer-1", "CUSTOMER");
    }

    private static JwtRequestPostProcessor organizerToken() {
        return user("organizer-1", "ORGANIZER");
    }

    private static JwtRequestPostProcessor adminToken() {
        return user("admin-1", "ADMIN");
    }

    @Nested
    class Me {

        @Test
        void anonymousGets401() throws Exception {
            mvc.perform(get(BASE + "/me")).andExpect(status().isUnauthorized());
        }

        @Test
        void customerSeesTheirOwnProfileFromTheTokenSubject() throws Exception {
            given(service.get("customer-1")).willReturn(customer);

            mvc.perform(get(BASE + "/me").with(customerToken()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.id").value("customer-1"))
                    .andExpect(jsonPath("$.email").value("buyer@demo.test"));
        }

        @Test
        void organizerAndAdminAlsoHaveAProfile() throws Exception {
            given(service.get("organizer-1")).willReturn(customer);
            given(service.get("admin-1")).willReturn(customer);

            mvc.perform(get(BASE + "/me").with(organizerToken())).andExpect(status().isOk());
            mvc.perform(get(BASE + "/me").with(adminToken())).andExpect(status().isOk());
        }
    }

    @Nested
    class AdminOnlyEndpoints {

        @BeforeEach
        void stubSearch() {
            given(service.search(any(), any(), any(), any())).willReturn(Page.empty());
        }

        @Test
        void anonymousGets401Everywhere() throws Exception {
            mvc.perform(get(BASE)).andExpect(status().isUnauthorized());
            mvc.perform(patch(BASE + "/x/roles").contentType("application/json").content("{\"roles\":[\"ADMIN\"]}"))
                    .andExpect(status().isUnauthorized());
            mvc.perform(patch(BASE + "/x/status").contentType("application/json").content("{\"enabled\":false}"))
                    .andExpect(status().isUnauthorized());
        }

        @Test
        void customerGets403Everywhere() throws Exception {
            mvc.perform(get(BASE).with(customerToken())).andExpect(status().isForbidden());
            mvc.perform(patch(BASE + "/x/roles").with(customerToken())
                            .contentType("application/json").content("{\"roles\":[\"ADMIN\"]}"))
                    .andExpect(status().isForbidden());
            mvc.perform(patch(BASE + "/x/status").with(customerToken())
                            .contentType("application/json").content("{\"enabled\":false}"))
                    .andExpect(status().isForbidden());
        }

        @Test
        void organizerGets403Everywhere() throws Exception {
            mvc.perform(get(BASE).with(organizerToken())).andExpect(status().isForbidden());
        }

        @Test
        void adminListsWithFilters() throws Exception {
            mvc.perform(get(BASE).param("role", "ORGANIZER").param("enabled", "true").with(adminToken()))
                    .andExpect(status().isOk());

            then(service).should().search(eq(Role.ORGANIZER), eq(true), isNull(), any());
        }

        @Test
        void invalidPageSizeIs400() throws Exception {
            mvc.perform(get(BASE).param("size", "1000").with(adminToken())).andExpect(status().isBadRequest());
        }

        @Test
        void adminChangesRoles() throws Exception {
            AppUser updated = AppUser.register("customer-1", "buyer@demo.test", "{bcrypt}hash", NOW);
            updated.changeRoles(EnumSet.of(Role.CUSTOMER, Role.ORGANIZER));
            given(service.changeRoles(eq("customer-1"), any())).willReturn(updated);

            mvc.perform(patch(BASE + "/customer-1/roles").with(adminToken())
                            .contentType("application/json").content("{\"roles\":[\"CUSTOMER\",\"ORGANIZER\"]}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.roles", org.hamcrest.Matchers.containsInAnyOrder("CUSTOMER", "ORGANIZER")));
        }

        @Test
        void emptyRoleSetIs400() throws Exception {
            mvc.perform(patch(BASE + "/customer-1/roles").with(adminToken())
                            .contentType("application/json").content("{\"roles\":[]}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void changingRolesOfAnUnknownUserIs404() throws Exception {
            given(service.changeRoles(eq("missing"), any())).willThrow(new UserNotFoundException("missing"));

            mvc.perform(patch(BASE + "/missing/roles").with(adminToken())
                            .contentType("application/json").content("{\"roles\":[\"CUSTOMER\"]}"))
                    .andExpect(status().isNotFound());
        }

        @Test
        void adminBlocksAUser() throws Exception {
            customer.disable();
            given(service.setEnabled("customer-1", false)).willReturn(customer);

            mvc.perform(patch(BASE + "/customer-1/status").with(adminToken())
                            .contentType("application/json").content("{\"enabled\":false}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.enabled").value(false));
        }
    }
}
