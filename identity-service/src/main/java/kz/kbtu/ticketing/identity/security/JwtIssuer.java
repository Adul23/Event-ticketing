package kz.kbtu.ticketing.identity.security;

import kz.kbtu.ticketing.identity.domain.Role;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Issues the access token every other service decodes: HS256, claims iss / sub / iat / exp /
 * roles (week 12). "sub" is the user's id (not the email), so booking's buyerId and
 * notification's recipientId compare the token subject directly, with no lookup back to identity.
 */
@Component
public class JwtIssuer {

    public static final Duration TTL = Duration.ofMinutes(15);
    private static final String ISSUER = "identity-service";

    private final JwtEncoder encoder;
    private final Clock clock;

    public JwtIssuer(JwtEncoder encoder, Clock clock) {
        this.encoder = encoder;
        this.clock = clock;
    }

    public IssuedToken issue(String subject, Set<Role> roles) {
        Instant now = clock.instant();
        var claims = JwtClaimsSet.builder()
                .issuer(ISSUER)
                .subject(subject)
                .issuedAt(now)
                .expiresAt(now.plus(TTL))
                .claim("roles", roles.stream().map(role -> "ROLE_" + role).collect(Collectors.toSet()))
                .build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = encoder.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new IssuedToken(token, TTL.toSeconds());
    }
}
