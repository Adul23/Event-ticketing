package kz.kbtu.ticketing.identity.web;

import kz.kbtu.ticketing.identity.application.AuthService;
import kz.kbtu.ticketing.identity.application.EmailAlreadyRegisteredException;
import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.security.IssuedToken;
import kz.kbtu.ticketing.identity.security.ResourceServerConfig;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Only ResourceServerConfig is imported, not AuthenticationBeansConfig: both endpoints are
 * permitAll, and AuthService itself is mocked, so no UserDetailsService / PasswordEncoder /
 * JwtEncoder bean is ever needed here.
 */
@WebMvcTest(AuthController.class)
@Import({ResourceServerConfig.class, IdentityExceptionHandler.class, IdentityWebMapper.class})
@ActiveProfiles("test")
class AuthControllerTest {

    private static final String BASE = "/api/v1/auth";

    @Autowired
    MockMvc mvc;

    @MockitoBean
    AuthService service;

    @Nested
    class Register {

        @Test
        void invalidEmailIs400() throws Exception {
            mvc.perform(post(BASE + "/register")
                            .contentType("application/json")
                            .content("{\"email\":\"not-an-email\",\"password\":\"Password123!\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void tooShortPasswordIs400() throws Exception {
            mvc.perform(post(BASE + "/register")
                            .contentType("application/json")
                            .content("{\"email\":\"buyer@demo.test\",\"password\":\"short\"}"))
                    .andExpect(status().isBadRequest());
        }

        @Test
        void validBodyReturns201WithLocationAndCustomerRole() throws Exception {
            AppUser user = AppUser.register("user-1", "buyer@demo.test", "{bcrypt}hash", Instant.now());
            given(service.register("buyer@demo.test", "Password123!")).willReturn(user);

            mvc.perform(post(BASE + "/register")
                            .contentType("application/json")
                            .content("{\"email\":\"buyer@demo.test\",\"password\":\"Password123!\"}"))
                    .andExpect(status().isCreated())
                    .andExpect(header().string("Location", "/api/v1/users/user-1"))
                    .andExpect(jsonPath("$.email").value("buyer@demo.test"))
                    .andExpect(jsonPath("$.roles[0]").value("CUSTOMER"));
        }

        @Test
        void takenEmailIs409() throws Exception {
            given(service.register("buyer@demo.test", "Password123!"))
                    .willThrow(new EmailAlreadyRegisteredException("buyer@demo.test"));

            mvc.perform(post(BASE + "/register")
                            .contentType("application/json")
                            .content("{\"email\":\"buyer@demo.test\",\"password\":\"Password123!\"}"))
                    .andExpect(status().isConflict());
        }
    }

    @Nested
    class Login {

        @Test
        void validCredentialsReturnABearerToken() throws Exception {
            given(service.login("buyer@demo.test", "Password123!")).willReturn(new IssuedToken("a.b.c", 900));

            mvc.perform(post(BASE + "/login")
                            .contentType("application/json")
                            .content("{\"email\":\"buyer@demo.test\",\"password\":\"Password123!\"}"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.accessToken").value("a.b.c"))
                    .andExpect(jsonPath("$.tokenType").value("Bearer"))
                    .andExpect(jsonPath("$.expiresIn").value(900));
        }

        @Test
        void wrongPasswordAndUnknownEmailLookIdentical() throws Exception {
            given(service.login("buyer@demo.test", "wrong")).willThrow(new BadCredentialsException("x"));
            given(service.login("unknown@demo.test", "whatever")).willThrow(new BadCredentialsException("x"));

            String wrongPassword = mvc.perform(post(BASE + "/login").contentType("application/json")
                            .content("{\"email\":\"buyer@demo.test\",\"password\":\"wrong\"}"))
                    .andExpect(status().isUnauthorized())
                    .andReturn().getResponse().getContentAsString();

            String unknownEmail = mvc.perform(post(BASE + "/login").contentType("application/json")
                            .content("{\"email\":\"unknown@demo.test\",\"password\":\"whatever\"}"))
                    .andExpect(status().isUnauthorized())
                    .andReturn().getResponse().getContentAsString();

            assertThat(wrongPassword).isEqualTo(unknownEmail);
        }

        @Test
        void missingBodyFieldIs400() throws Exception {
            mvc.perform(post(BASE + "/login").contentType("application/json").content("{\"email\":\"\"}"))
                    .andExpect(status().isBadRequest());
        }
    }
}
