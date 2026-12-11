package kz.kbtu.ticketing.identity.domain;

/** The only three roles the system knows. Persisted as the enum name; sent in the JWT as "ROLE_" + name(). */
public enum Role {
    CUSTOMER,
    ORGANIZER,
    ADMIN
}
