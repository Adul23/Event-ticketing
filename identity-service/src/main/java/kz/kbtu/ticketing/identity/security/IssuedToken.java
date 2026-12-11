package kz.kbtu.ticketing.identity.security;

/** What AuthService.login() hands back to the web layer. */
public record IssuedToken(String accessToken, long expiresInSeconds) {
}
