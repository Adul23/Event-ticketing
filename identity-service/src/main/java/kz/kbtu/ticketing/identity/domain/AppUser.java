package kz.kbtu.ticketing.identity.domain;

import java.time.Instant;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;

/**
 * Aggregate root. AppUser -> UserRole is a plain one-to-many: a user can hold several of the
 * three roles (CUSTOMER, ORGANIZER, ADMIN). Role changes and enable/disable always go through a
 * method here, never through a setter, so the "at least one role" rule can never be bypassed.
 * AppUser does not implement Spring Security's UserDetails on purpose: that is a framework
 * concern of the security package (AppUserDetails), not of the domain.
 */
public class AppUser {

    private final String id;
    private final String email;
    private final String passwordHash;
    private final Instant createdAt;

    private Set<Role> roles;
    private boolean enabled;

    private AppUser(String id, String email, String passwordHash, Set<Role> roles, boolean enabled,
                    Instant createdAt) {
        this.id = Objects.requireNonNull(id, "id");
        this.email = Objects.requireNonNull(email, "email");
        this.passwordHash = Objects.requireNonNull(passwordHash, "passwordHash");
        this.roles = EnumSet.copyOf(requireAtLeastOneRole(roles));
        this.enabled = enabled;
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
    }

    /** A freshly registered user: always CUSTOMER only. ORGANIZER/ADMIN are granted later by an ADMIN. */
    public static AppUser register(String id, String email, String encodedPassword, Instant now) {
        return new AppUser(id, email, encodedPassword, EnumSet.of(Role.CUSTOMER), true, now);
    }

    /** Rebuilds a user loaded from the database. Used only by the persistence mapper. */
    public static AppUser restore(String id, String email, String passwordHash, Set<Role> roles,
                                  boolean enabled, Instant createdAt) {
        return new AppUser(id, email, passwordHash, roles, enabled, createdAt);
    }

    /** ADMIN replaces the full role set. Rule: a user must always keep at least one role. */
    public void changeRoles(Set<Role> newRoles) {
        this.roles = EnumSet.copyOf(requireAtLeastOneRole(newRoles));
    }

    public void enable() {
        this.enabled = true;
    }

    public void disable() {
        this.enabled = false;
    }

    public boolean hasRole(Role role) {
        return roles.contains(role);
    }

    public boolean isOwnedBy(String userId) {
        return id.equals(userId);
    }

    private static Set<Role> requireAtLeastOneRole(Set<Role> roles) {
        if (roles == null || roles.isEmpty()) {
            throw new RoleAssignmentException("A user must have at least one role");
        }
        return roles;
    }

    // ---- getters (no setters on purpose) ----

    public String getId() { return id; }
    public String getEmail() { return email; }
    public String getPasswordHash() { return passwordHash; }
    public Set<Role> getRoles() { return Set.copyOf(roles); }
    public boolean isEnabled() { return enabled; }
    public Instant getCreatedAt() { return createdAt; }
}
