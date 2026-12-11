/**
 * Domain layer: AppUser and Role. Plain Java, no Spring, no JPA.
 * The "at least one role" rule lives here, in AppUser.changeRoles, so it can never be bypassed
 * by a service that just overwrites the role set.
 */
package kz.kbtu.ticketing.identity.domain;
