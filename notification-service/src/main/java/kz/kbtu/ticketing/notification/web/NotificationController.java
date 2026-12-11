package kz.kbtu.ticketing.notification.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import kz.kbtu.ticketing.notification.application.NotificationService;
import kz.kbtu.ticketing.notification.domain.NotificationStatus;
import kz.kbtu.ticketing.notification.domain.NotificationType;
import kz.kbtu.ticketing.notification.web.dto.NotificationDetailsResponse;
import kz.kbtu.ticketing.notification.web.dto.NotificationResponse;
import kz.kbtu.ticketing.notification.web.dto.PageResponse;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/v1/notifications")
@Tag(name = "Notifications")
@SecurityRequirement(name = "bearer")
public class NotificationController {

    private static final String PROBLEM = "application/problem+json";

    private final NotificationService service;
    private final NotificationWebMapper mapper;

    public NotificationController(NotificationService service, NotificationWebMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @Operation(summary = "My notifications", description = "Paged, newest first, optional filters.")
    @ApiResponse(responseCode = "200", description = "One page")
    @ApiResponse(responseCode = "400", description = "Invalid filter or page", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @GetMapping
    public PageResponse<NotificationResponse> mine(@AuthenticationPrincipal Jwt jwt,
                                                   @RequestParam(required = false) NotificationType type,
                                                   @RequestParam(required = false) NotificationStatus status,
                                                   @RequestParam(defaultValue = "0") @Min(0) int page,
                                                   @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = service.search(jwt.getSubject(), type, status, null, newestFirst(page, size));
        return PageResponse.of(result.map(mapper::toResponse));
    }

    @Operation(summary = "One notification with its send attempts")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "400", description = "Id is not a UUID", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not your notification", content = @Content)
    @ApiResponse(responseCode = "404", description = "Notification not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PreAuthorize("hasRole('ADMIN') or @notificationGuard.isOwner(#id, authentication)")
    @GetMapping("/{id}")
    public NotificationDetailsResponse get(@PathVariable UUID id) {
        return mapper.toDetails(service.get(id));
    }

    @Operation(summary = "Mark my notification as read", description = "Only a SENT notification; repeating it keeps the first time.")
    @ApiResponse(responseCode = "200", description = "Marked as read")
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not your notification", content = @Content)
    @ApiResponse(responseCode = "404", description = "Notification not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Not delivered yet", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PreAuthorize("@notificationGuard.isOwner(#id, authentication)")
    @PatchMapping("/{id}/read")
    public NotificationDetailsResponse markRead(@PathVariable UUID id) {
        return mapper.toDetails(service.markRead(id));
    }

    @Operation(summary = "All notifications (ADMIN)", description = "Paged, newest first, optional filters.")
    @ApiResponse(responseCode = "200", description = "One page")
    @ApiResponse(responseCode = "400", description = "Invalid filter or page", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not an ADMIN", content = @Content)
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/admin")
    public PageResponse<NotificationResponse> all(@RequestParam(required = false) String recipientId,
                                                  @RequestParam(required = false) UUID bookingId,
                                                  @RequestParam(required = false) NotificationType type,
                                                  @RequestParam(required = false) NotificationStatus status,
                                                  @RequestParam(defaultValue = "0") @Min(0) int page,
                                                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = service.search(recipientId, type, status, bookingId, newestFirst(page, size));
        return PageResponse.of(result.map(mapper::toResponse));
    }

    @Operation(summary = "Retry a FAILED notification (ADMIN)", description = "One immediate extra attempt; the response shows the result.")
    @ApiResponse(responseCode = "200", description = "Attempt made: status SENT, or FAILED again")
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not an ADMIN", content = @Content)
    @ApiResponse(responseCode = "404", description = "Notification not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Not FAILED, or changed concurrently", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PreAuthorize("hasRole('ADMIN')")
    @PostMapping("/{id}/retry")
    public NotificationDetailsResponse retry(@PathVariable UUID id) {
        return mapper.toDetails(service.retry(id));
    }

    @Operation(summary = "Counts by status and type (ADMIN)")
    @ApiResponse(responseCode = "200", description = "Stats")
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not an ADMIN", content = @Content)
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping("/stats")
    public NotificationService.Stats stats() {
        return service.stats();
    }

    private static Pageable newestFirst(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.DESC, "createdAt"));
    }
}
