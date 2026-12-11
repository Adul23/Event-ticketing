package kz.kbtu.ticketing.identity.web.dto;

import jakarta.validation.constraints.NotEmpty;
import kz.kbtu.ticketing.identity.domain.Role;

import java.util.Set;

/** Replaces the full role set. Empty is rejected here (400) and, defensively, again in the domain (422). */
public record ChangeRolesRequest(@NotEmpty Set<Role> roles) {
}
