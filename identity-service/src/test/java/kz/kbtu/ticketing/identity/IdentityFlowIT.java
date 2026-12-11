package kz.kbtu.ticketing.identity;

import kz.kbtu.ticketing.identity.domain.Role;
import kz.kbtu.ticketing.identity.support.AbstractIntegrationTest;
import kz.kbtu.ticketing.identity.web.dto.LoginRequest;
import kz.kbtu.ticketing.identity.web.dto.RegisterRequest;
import kz.kbtu.ticketing.identity.web.dto.TokenResponse;
import kz.kbtu.ticketing.identity.web.dto.UserResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * End to end against a real PostgreSQL (Testcontainers): register -> log in -> read own profile.
 * Also checks that the seeded demo users (V3) and the ADMIN-only endpoints actually enforce roles.
 */
class IdentityFlowIT extends AbstractIntegrationTest {

    @LocalServerPort
    int port;

    @Autowired
    TestRestTemplate rest;

    private String url(String path) {
        return "http://localhost:" + port + path;
    }

    @Test
    void registerThenLoginThenReadOwnProfile() {
        var register = new RegisterRequest("new-buyer@demo.test", "Password123!");
        var created = rest.postForEntity(url("/api/v1/auth/register"), register, UserResponse.class);
        assertThat(created.getStatusCode()).isEqualTo(HttpStatus.CREATED);
        assertThat(created.getHeaders().getLocation()).isNotNull();
        assertThat(created.getBody().roles()).containsExactly(Role.CUSTOMER);

        var login = rest.postForEntity(url("/api/v1/auth/login"),
                new LoginRequest("new-buyer@demo.test", "Password123!"), TokenResponse.class);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        String token = login.getBody().accessToken();
        assertThat(token).isNotBlank();

        var me = rest.exchange(url("/api/v1/users/me"), HttpMethod.GET, authorized(token), UserResponse.class);
        assertThat(me.getStatusCode()).isEqualTo(HttpStatus.OK);
        assertThat(me.getBody().email()).isEqualTo("new-buyer@demo.test");
    }

    @Test
    void wrongPasswordIs401WithOneGenericMessage() {
        var response = rest.postForEntity(url("/api/v1/auth/login"),
                new LoginRequest("customer@demo.test", "not-the-password"), String.class);

        assertThat(response.getStatusCode()).isEqualTo(HttpStatus.UNAUTHORIZED);
        assertThat(response.getBody()).contains("Invalid email or password");
    }

    @Test
    void seededAdminCanListUsersButSeededCustomerCannot() {
        String adminToken = login("admin@demo.test", "Admin123!");
        String customerToken = login("customer@demo.test", "Customer123!");

        var asAdmin = rest.exchange(url("/api/v1/users"), HttpMethod.GET, authorized(adminToken), String.class);
        assertThat(asAdmin.getStatusCode()).isEqualTo(HttpStatus.OK);

        var asCustomer = rest.exchange(url("/api/v1/users"), HttpMethod.GET, authorized(customerToken), String.class);
        assertThat(asCustomer.getStatusCode()).isEqualTo(HttpStatus.FORBIDDEN);
    }

    private String login(String email, String password) {
        var login = rest.postForEntity(url("/api/v1/auth/login"), new LoginRequest(email, password), TokenResponse.class);
        assertThat(login.getStatusCode()).isEqualTo(HttpStatus.OK);
        return login.getBody().accessToken();
    }

    private static HttpEntity<Void> authorized(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return new HttpEntity<>(headers);
    }
}
