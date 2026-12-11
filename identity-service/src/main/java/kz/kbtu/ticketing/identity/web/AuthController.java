package kz.kbtu.ticketing.identity.web;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import kz.kbtu.ticketing.identity.application.AuthService;
import kz.kbtu.ticketing.identity.domain.AppUser;
import kz.kbtu.ticketing.identity.web.dto.LoginRequest;
import kz.kbtu.ticketing.identity.web.dto.RegisterRequest;
import kz.kbtu.ticketing.identity.web.dto.TokenResponse;
import kz.kbtu.ticketing.identity.web.dto.UserResponse;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.net.URI;

/** No @PreAuthorize here: both endpoints are permitAll in ResourceServerConfig. */
@RestController
@RequestMapping("/api/v1/auth")
@Tag(name = "Auth")
public class AuthController {

    private static final String PROBLEM = "application/problem+json";

    private final AuthService service;
    private final IdentityWebMapper mapper;

    public AuthController(AuthService service, IdentityWebMapper mapper) {
        this.service = service;
        this.mapper = mapper;
    }

    @Operation(summary = "Register", description = "Always creates a CUSTOMER. An ADMIN grants ORGANIZER/ADMIN later.")
    @ApiResponse(responseCode = "201", description = "Created")
    @ApiResponse(responseCode = "400", description = "Invalid body", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "409", description = "Email already registered", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/register")
    public ResponseEntity<UserResponse> register(@Valid @RequestBody RegisterRequest request) {
        AppUser user = service.register(request.email(), request.password());
        return ResponseEntity.created(URI.create("/api/v1/users/" + user.getId())).body(mapper.toResponse(user));
    }

    @Operation(summary = "Log in", description = "Returns a 15-minute bearer token (week 12).")
    @ApiResponse(responseCode = "200", description = "Token issued")
    @ApiResponse(responseCode = "400", description = "Invalid body", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @ApiResponse(responseCode = "401", description = "Wrong email or password, or account disabled - same message for all three", content = @Content(mediaType = PROBLEM, schema = @Schema(implementation = ProblemDetail.class)))
    @PostMapping("/login")
    public TokenResponse login(@Valid @RequestBody LoginRequest request) {
        var token = service.login(request.email(), request.password());
        return TokenResponse.bearer(token.accessToken(), token.expiresInSeconds());
    }
}
