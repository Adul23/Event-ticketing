package kz.kbtu.ticketing.catalog.web.dto;

import jakarta.validation.constraints.NotNull;
import kz.kbtu.ticketing.catalog.domain.EventStatus;

/** PATCH /api/v1/events/{id}/status: DRAFT -> ON_SALE, ON_SALE <-> CLOSED. */
public record ChangeStatusRequest(@NotNull EventStatus status) {
}
