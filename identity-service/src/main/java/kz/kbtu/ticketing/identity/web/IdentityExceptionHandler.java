package kz.kbtu.ticketing.identity.web;

import kz.kbtu.ticketing.identity.application.EmailAlreadyRegisteredException;
import kz.kbtu.ticketing.identity.application.UserNotFoundException;
import kz.kbtu.ticketing.identity.domain.RoleAssignmentException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.authentication.AccountStatusException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * TEMPORARY - replace with the shared @RestControllerAdvice from common (owned by C).
 * Our exceptions -> RFC 7807 ProblemDetail. The parent class already turns Spring's own errors
 * (invalid body, unknown enum value, @Min/@Max on params) into 400 ProblemDetails.
 */
@RestControllerAdvice
public class IdentityExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(UserNotFoundException.class)
    ProblemDetail notFound(UserNotFoundException e) {
        return problem(HttpStatus.NOT_FOUND, "Not found", e.getMessage());
    }

    @ExceptionHandler(EmailAlreadyRegisteredException.class)
    ProblemDetail conflict(EmailAlreadyRegisteredException e) {
        return problem(HttpStatus.CONFLICT, "Conflict", e.getMessage());
    }

    @ExceptionHandler(RoleAssignmentException.class)
    ProblemDetail unprocessable(RoleAssignmentException e) {
        return problem(HttpStatus.UNPROCESSABLE_ENTITY, "Business rule violated", e.getMessage());
    }

    /**
     * One message whether the email does not exist, the password is wrong (Spring Security's
     * DaoAuthenticationProvider already hides which one it is - hideUserNotFoundExceptions,
     * the default) or the account is blocked: an attacker must not learn which emails are
     * registered, or which ones an ADMIN has blocked.
     */
    @ExceptionHandler({BadCredentialsException.class, AccountStatusException.class})
    ProblemDetail unauthorized(RuntimeException e) {
        return problem(HttpStatus.UNAUTHORIZED, "Unauthorized", "Invalid email or password");
    }

    private static ProblemDetail problem(HttpStatus status, String title, String detail) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, detail);
        problem.setTitle(title);
        return problem;
    }
}
