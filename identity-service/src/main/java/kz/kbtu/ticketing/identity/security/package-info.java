/**
 * Everything JWT and authentication: AppUserDetails, JpaUserDetailsService, JwtIssuer, and,
 * until common provides it, ResourceServerConfig (JwtDecoder/JwtAuthenticationConverter/CORS,
 * the half every other service also needs) and AuthenticationBeansConfig (PasswordEncoder/
 * AuthenticationManager/JwtEncoder, identity-only: it is the only service that issues tokens).
 */
package kz.kbtu.ticketing.identity.security;
