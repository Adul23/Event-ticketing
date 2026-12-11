package kz.kbtu.ticketing.identity.web.dto;

import kz.kbtu.ticketing.identity.domain.Role;

import java.time.Instant;
import java.util.Set;

public record UserResponse(String id, String email, Set<Role> roles, boolean enabled, Instant createdAt) {
}
