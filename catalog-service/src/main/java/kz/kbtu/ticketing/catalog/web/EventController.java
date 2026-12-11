package kz.kbtu.ticketing.catalog.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;
import kz.kbtu.ticketing.catalog.application.EventService;
import kz.kbtu.ticketing.catalog.domain.Event;
import kz.kbtu.ticketing.catalog.domain.EventStatus;
import kz.kbtu.ticketing.catalog.security.CurrentActor;
import kz.kbtu.ticketing.catalog.web.dto.ChangeStatusRequest;
import kz.kbtu.ticketing.catalog.web.dto.CreateEventRequest;
import kz.kbtu.ticketing.catalog.web.dto.EventDetailsResponse;
import kz.kbtu.ticketing.catalog.web.dto.EventSummaryResponse;
import kz.kbtu.ticketing.catalog.web.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.Clock;
import java.time.Instant;

@RestController
@RequestMapping("/api/v1/events")
@Validated
@Tag(name = "Events")
public class EventController {

    private final EventService events;
    private final Clock clock;

    public EventController(EventService events, Clock clock) {
        this.events = events;
        this.clock = clock;
    }

    @GetMapping
    @Operation(summary = "List events, soonest first. Public. status defaults to ON_SALE; DRAFT needs ORGANIZER/ADMIN")
    public PageResponse<EventSummaryResponse> list(
            @RequestParam(required = false) EventStatus status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant to,
            @RequestParam(required = false) @Size(max = 100) String q,
            @RequestParam(defaultValue = "0") @Min(0) int page,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var pageable = PageRequest.of(page, size, Sort.by("startsAt").ascending().and(Sort.by("id")));
        Instant now = clock.instant();
        return PageResponse.of(events.search(CurrentActor.get(), status, from, to, q, pageable),
                summary -> CatalogWebMapper.toSummary(summary, now));
    }

    @GetMapping("/{id}")
    @Operation(summary = "One event with all its seats and prices. Public; used by booking-service")
    public EventDetailsResponse get(@PathVariable Long id) {
        return CatalogWebMapper.toDetails(events.get(id, CurrentActor.get()), clock);
    }

    @PostMapping
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Create an event (as DRAFT) with its seats")
    public ResponseEntity<EventDetailsResponse> create(@Valid @RequestBody CreateEventRequest request) {
        Event event = events.create(CurrentActor.get(), CatalogWebMapper.toCommand(request));
        var location = ServletUriComponentsBuilder.fromCurrentRequest().path("/{id}")
                .buildAndExpand(event.getId()).toUri();
        return ResponseEntity.created(location).body(CatalogWebMapper.toDetails(event, clock));
    }

    @PatchMapping("/{id}/status")
    @PreAuthorize("hasAnyRole('ORGANIZER', 'ADMIN')")
    @SecurityRequirement(name = "bearer")
    @Operation(summary = "Put on sale / close sales. Only the event's organizer or ADMIN")
    public EventDetailsResponse changeStatus(@PathVariable Long id, @Valid @RequestBody ChangeStatusRequest request) {
        return CatalogWebMapper.toDetails(events.changeStatus(id, request.status(), CurrentActor.get()), clock);
    }
}
