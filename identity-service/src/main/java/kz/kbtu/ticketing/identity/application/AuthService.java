package kz.kbtu.ticketing.identity.application;

import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.persistence.AppUserPersistenceAdapter;
import kz.kbtu.ticketing.identity.security.AppUserDetails;
import kz.kbtu.ticketing.identity.security.IssuedToken;
import kz.kbtu.ticketing.identity.security.JwtIssuer;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.util.UUID;

/**
 * register() and login(). The buyer never chooses their own role at sign-up: every new account
 * is CUSTOMER only; ORGANIZER / ADMIN are granted later by an ADMIN (PATCH /users/{id}/roles).
 * That is a deliberate security choice, not an oversight: self-service elevation would let any
 * visitor mint themselves an ORGANIZER or ADMIN account.
 */
@Service
public class AuthService {

    private final AppUserPersistenceAdapter users;
    private final PasswordEncoder passwordEncoder;
    private final AuthenticationManager authenticationManager;
    private final JwtIssuer jwtIssuer;
    private final Clock clock;

    public AuthService(AppUserPersistenceAdapter users, PasswordEncoder passwordEncoder,
                       AuthenticationManager authenticationManager, JwtIssuer jwtIssuer, Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.authenticationManager = authenticationManager;
        this.jwtIssuer = jwtIssuer;
        this.clock = clock;
    }

    @Transactional
    public AppUser register(String email, String rawPassword) {
        if (users.existsByEmail(email)) {
            throw new EmailAlreadyRegisteredException(email);
        }
        AppUser user = AppUser.register(UUID.randomUUID().toString(), email,
                passwordEncoder.encode(rawPassword), clock.instant());
        return users.save(user);
    }

    /**
     * Spring Security hides whether the email exists: DaoAuthenticationProvider throws the same
     * BadCredentialsException either way (hideUserNotFoundExceptions, the default), and
     * IdentityExceptionHandler turns every case - unknown email, wrong password, disabled
     * account - into the same 401 message, so an attacker learns nothing about which emails
     * are registered.
     */
    public IssuedToken login(String email, String rawPassword) {
        var authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, rawPassword));
        var principal = (AppUserDetails) authentication.getPrincipal();
        return jwtIssuer.issue(principal.getId(), principal.getRoles());
    }
}
