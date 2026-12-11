package kz.kbtu.ticketing.catalog.security;

import kz.kbtu.ticketing.catalog.application.Actor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.Set;
import java.util.stream.Collectors;

/** The caller as the application layer sees it. Anonymous on public endpoints called without a token. */
public final class CurrentActor {

    private CurrentActor() {
    }

    public static Actor get() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (!(authentication instanceof JwtAuthenticationToken jwt)) {
            return Actor.ANONYMOUS;
        }
        Set<String> roles = jwt.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
        return new Actor(jwt.getName(), roles.contains("ROLE_ORGANIZER"), roles.contains("ROLE_ADMIN"));
    }
}
