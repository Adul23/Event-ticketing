/**
 * Shared REST error handling: base exceptions with a fixed HTTP status and an auto-configured
 * {@code @RestControllerAdvice} that turns them into RFC 7807 ProblemDetail responses.
 * A service that declares its own ResponseEntityExceptionHandler bean keeps it; the shared one then backs off.
 */
package kz.kbtu.ticketing.common.web;
