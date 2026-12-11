package kz.kbtu.ticketing.identity.web.dto;

/** Body of PATCH /api/v1/users/{id}/status. true = unblock, false = block. */
public record UpdateStatusRequest(boolean enabled) {
}
