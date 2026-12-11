package kz.kbtu.ticketing.identity.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import kz.kbtu.ticketing.identity.application.UserService;
import kz.kbtu.ticketing.identity.domain.Role;
import kz.kbtu.ticketing.identity.web.dto.ChangeRolesRequest;
import kz.kbtu.ticketing.identity.web.dto.PageResponse;
import kz.kbtu.ticketing.identity.web.dto.UpdateStatusRequest;
import kz.kbtu.ticketing.identity.web.dto.UserResponse;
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
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Thin controller: read the request, call the service, map to DTO. No business rules here. */
@RestController
@RequestMapping("/api/v1/users")
@Tag(name = "Users")
@SecurityRequirement(name = "bearer")
public class UserController {

    private static final String PROBLEM = "application/problem+json";

    private final UserService service;
    private final IdentityWebMapper mapper;

    public UserController(UserService service, IdentityWebMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @Operation(summary = "My profile", description = "The id comes from the JWT subject, never from a path or query parameter.")
    @ApiResponse(responseCode = "200", description = "Found")
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @GetMapping("/me")
    public UserResponse me(@AuthenticationPrincipal Jwt jwt) {
        return mapper.toResponse(service.get(jwt.getSubject()));
    }

    @Operation(summary = "All users (ADMIN)", description = "Paged, optional filters: role, enabled, email (substring, case-insensitive).")
    @ApiResponse(responseCode = "200", description = "One page")
    @ApiResponse(responseCode = "400", description = "Invalid filter or page", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not an ADMIN", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PreAuthorize("hasRole('ADMIN')")
    @GetMapping
    public PageResponse<UserResponse> all(@RequestParam(required = false) Role role,
                                          @RequestParam(required = false) Boolean enabled,
                                          @RequestParam(required = false) String email,
                                          @RequestParam(defaultValue = "0") @Min(0) int page,
                                          @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var result = service.search(role, enabled, email, oldestFirst(page, size));
        return PageResponse.of(result.map(mapper::toResponse));
    }

    @Operation(summary = "Change roles (ADMIN)", description = "Replaces the full role set. At least one role must remain.")
    @ApiResponse(responseCode = "200", description = "Updated")
    @ApiResponse(responseCode = "400", description = "Empty role set", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not an ADMIN", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "User not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/roles")
    public UserResponse changeRoles(@PathVariable String id, @Valid @RequestBody ChangeRolesRequest request) {
        return mapper.toResponse(service.changeRoles(id, request.roles()));
    }

    @Operation(summary = "Block / unblock (ADMIN)", description = "A blocked user can no longer log in (same 401 message as a wrong password).")
    @ApiResponse(responseCode = "200", description = "Updated")
    @ApiResponse(responseCode = "401", description = "No or invalid token", content = @Content)
    @ApiResponse(responseCode = "403", description = "Not an ADMIN", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "404", description = "User not found", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PreAuthorize("hasRole('ADMIN')")
    @PatchMapping("/{id}/status")
    public UserResponse setStatus(@PathVariable String id, @Valid @RequestBody UpdateStatusRequest request) {
        return mapper.toResponse(service.setEnabled(id, request.enabled()));
    }

    /** We build the Pageable ourselves, so a client cannot sort by an unknown field (500). */
    private static Pageable oldestFirst(int page, int size) {
        return PageRequest.of(page, size, Sort.by(Sort.Direction.ASC, "createdAt"));
    }
}
