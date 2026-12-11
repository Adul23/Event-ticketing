package kz.kbtu.ticketing.booking.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class SecurityConfigTest {

    private final SecurityConfig config = new SecurityConfig();

    @Test
    void decoderRefusesASecretShorterThan32Bytes() {
        assertThatThrownBy(() -> config.jwtDecoder("too-short"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("32 bytes");
    }

    @Test
    void rolesClaimBecomesAuthoritiesWithoutExtraPrefix() {
        Jwt jwt = Jwt.withTokenValue("t").header("alg", "HS256").subject("root")
                .claim("roles", List.of("ROLE_ADMIN", "ROLE_CUSTOMER"))
                .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();

        var authorities = config.jwtAuthenticationConverter().convert(jwt).getAuthorities();

        assertThat(authorities).extracting(GrantedAuthority::getAuthority)
                .containsExactlyInAnyOrder("ROLE_ADMIN", "ROLE_CUSTOMER");   // not "ROLE_ROLE_ADMIN"
    }
}
