package kz.kbtu.ticketing.booking.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import kz.kbtu.ticketing.booking.application.BookingService;
import kz.kbtu.ticketing.booking.domain.Booking;
import kz.kbtu.ticketing.booking.domain.BookingStatus;
import kz.kbtu.ticketing.booking.web.dto.BookingResponse;
import kz.kbtu.ticketing.booking.web.dto.CreateBookingRequest;
import kz.kbtu.ticketing.booking.web.dto.PageResponse;
import kz.kbtu.ticketing.booking.web.dto.PaymentResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;
import java.util.UUID;

/**
 * Thin controller: read the request, call the service, map to DTO. No business rules here.
 * Access: every endpoint needs a token (SecurityConfig); @PreAuthorize adds the role / owner rule.
 * Not the owner -> 403 (see README).
 */
@RestController
@RequestMapping("/api/v1/bookings")
@Tag(name = "Bookings")
@SecurityRequirement(name = "bearer")
public class BookingController {

    private static final String PROBLEM = "application/problem+json";

    private final BookingService service;
    private final BookingWebMapper mapper;

    public BookingController(BookingService service, BookingWebMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @Operation(summary = "Book seats",
            description = "Starts the booking. The result (CONFIRMED / REJECTED / CANCELLED) comes later: poll the Location.")
    @ApiResponse(responseCode = "202", description = "Accepted, booking is PENDING")
    @ApiResponse(responseCode = "400", description = "Invalid body", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not a CUSTOMER", content = @Content)
    @ApiResponse(responseCode = "404", description = "Event not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "422", description = "Business rule broken (more than 6 seats, not on sale, card rejected)", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Catalog or payment provider unavailable", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping
    @PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<BookingResponse> create(@AuthenticationPrincipal Jwt jwt,
                                                  @Valid @RequestBody CreateBookingRequest request) {
        // buyer = token subject, never a field from the body
        Booking booking = service.create(jwt.getSubject(), request.eventId(), request.seatIds(), request.cardNumber());
        // relative Location: correct behind the gateway, where our own host name means nothing to the client
        return ResponseEntity.accepted()
                .location(URI.create("/api/v1/bookings/" + booking.getId()))
                .body(mapper.toResponse(booking));
    }

    @Operation(summary = "Get one booking")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "400", description = "Id is not a UUID", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not your booking", content = @Content)
    @ApiResponse(responseCode = "404", description = "Booking not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}")
    @PreAuthorize("hasRole('ADMIN') or @bookingGuard.isOwner(#id, authentication)")
    public BookingResponse get(@PathVariable UUID id) {
        return mapper.toResponse(service.get(id));
    }

    @Operation(summary = "My bookings", description = "Paged, newest first, optional filters.")
    @ApiResponse(responseCode = "200", description = "One page")
    @ApiResponse(responseCode = "400", description = "Invalid filter or page", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @GetMapping
    public PageResponse<BookingResponse> mine(@AuthenticationPrincipal Jwt jwt,
                                              @RequestParam(required = false) BookingStatus status,
                                              @RequestParam(required = false) Long eventId,
                                              @RequestParam(defaultValue = "0") @Min(0) int page,
                                              @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = service.search(jwt.getSubject(), status, eventId, newestFirst(page, size));
        return PageResponse.of(result.map(mapper::toResponse));
    }

    @Operation(summary = "All bookings (ADMIN)", description = "Paged, newest first, optional filters.")
    @ApiResponse(responseCode = "200", description = "One page")
    @ApiResponse(responseCode = "400", description = "Invalid filter or page", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not an ADMIN", content = @Content)
    @GetMapping("/admin")
    @PreAuthorize("hasRole('ADMIN')")
    public PageResponse<BookingResponse> all(@RequestParam(required = false) String buyerId,
                                             @RequestParam(required = false) BookingStatus status,
                                             @RequestParam(required = false) Long eventId,
                                             @RequestParam(defaultValue = "0") @Min(0) int page,
                                             @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = service.search(buyerId, status, eventId, newestFirst(page, size));
        return PageResponse.of(result.map(mapper::toResponse));
    }

    @Operation(summary = "Cancel my booking (owner only)",
            description = "PENDING: payment voided. CONFIRMED: only >= 24 h before start, payment refunded first.")
    @ApiResponse(responseCode = "200", description = "Cancelled")
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not your booking", content = @Content)
    @ApiResponse(responseCode = "404", description = "Booking not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Wrong status, less than 24 h before start, or changed concurrently", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "503", description = "Refund not possible right now, booking stays CONFIRMED", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/{id}/cancel")
    @PreAuthorize("@bookingGuard.isOwner(#id, authentication)")
    public BookingResponse cancel(@PathVariable UUID id) {
        return mapper.toResponse(service.cancel(id));
    }

    @Operation(summary = "Payment of a booking", description = "Status and masked card only.")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not your booking", content = @Content)
    @ApiResponse(responseCode = "404", description = "Booking not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @GetMapping("/{id}/payment")
    @PreAuthorize("hasRole('ADMIN') or @bookingGuard.isOwner(#id, authentication)")
    public PaymentResponse payment(@PathVariable UUID id) {
        return mapper.toPaymentResponse(service.get(id));
    }

    /** We build the Pageable ourselves, so a client cannot sort by an unknown field (500). */
    private static Pageable newestFirst(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
