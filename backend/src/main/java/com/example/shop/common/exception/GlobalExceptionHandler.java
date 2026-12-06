package com.example.shop.common.exception;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import lombok.extern.slf4j.Slf4j;

/**
 * Turns every exception that escapes a controller into a ProblemDetail (RFC 9457) body
 * carrying our numeric {@code code} and a {@code timestamp}.
 *
 * Extending ResponseEntityExceptionHandler means Spring MVC's own errors (unknown route,
 * wrong HTTP method, unreadable JSON, missing parameter...) come out in the same shape.
 */
@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final String CODE = "code";
    private static final String TIMESTAMP = "timestamp";
    private static final String ERRORS = "errors";

    /** One entry in the "errors" list of a validation failure. */
    public record FieldViolation(String field, String message) {
    }

    // ---------------------------------------------------------------------
    // Our own exceptions
    // ---------------------------------------------------------------------

    @ExceptionHandler(AppException.class)
    public ProblemDetail handleAppException(AppException ex) {
        ErrorCode errorCode = ex.getErrorCode();
        if (errorCode.getStatus().is5xxServerError()) {
            log.error("AppException {}: {}", errorCode.getCode(), ex.getMessage(), ex);
        } else {
            log.debug("AppException {}: {}", errorCode.getCode(), ex.getMessage());
        }
        return problem(errorCode, ex.getMessage());
    }

    // ---------------------------------------------------------------------
    // Security exceptions thrown from inside a controller/service
    // (e.g. @PreAuthorize). Without these, the catch-all below would turn a
    // 403 into a 500. Errors raised in the security filter chain never reach
    // this class; those are handled by the entry point / access-denied
    // handler in step 8.
    // ---------------------------------------------------------------------

    @ExceptionHandler(AuthenticationException.class)
    public ProblemDetail handleAuthentication(AuthenticationException ex) {
        return problem(ErrorCode.UNAUTHENTICATED, ErrorCode.UNAUTHENTICATED.getMessageTemplate());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail handleAccessDenied(AccessDeniedException ex) {
        return problem(ErrorCode.FORBIDDEN, ErrorCode.FORBIDDEN.getMessageTemplate());
    }

    // ---------------------------------------------------------------------
    // Validation
    // ---------------------------------------------------------------------

    /** @Valid on a @RequestBody DTO failed. */
    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        List<FieldViolation> violations = ex.getBindingResult().getAllErrors().stream()
                .map(error -> new FieldViolation(
                        error instanceof FieldError fieldError ? fieldError.getField() : error.getObjectName(),
                        error.getDefaultMessage()))
                .toList();

        return validationResponse(ex, violations, headers, request);
    }

    /** Constraints directly on @PathVariable / @RequestParam (e.g. @Min(1) Long id) failed. */
    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {

        List<FieldViolation> violations = ex.getParameterValidationResults().stream()
                .flatMap(result -> result.getResolvableErrors().stream()
                        .map(error -> new FieldViolation(
                                result.getMethodParameter().getParameterName(),
                                error.getDefaultMessage())))
                .toList();

        return validationResponse(ex, violations, headers, request);
    }

    // ---------------------------------------------------------------------
    // Catch-all: anything we didn't anticipate
    // ---------------------------------------------------------------------

    @ExceptionHandler(Exception.class)
    public ProblemDetail handleUnexpected(Exception ex) {
        // Full stack trace goes to the log; the client only ever sees the generic message,
        // never ex.getMessage() (it can contain SQL, class names, file paths...).
        log.error("Unhandled exception", ex);
        return problem(ErrorCode.INTERNAL_ERROR, ErrorCode.INTERNAL_ERROR.getMessageTemplate());
    }

    // ---------------------------------------------------------------------
    // Every response built by ResponseEntityExceptionHandler passes through
    // here. Spring's built-in errors don't know about our numeric codes, so
    // we add one based on the HTTP status.
    // ---------------------------------------------------------------------

    @Override
    protected ResponseEntity<Object> createResponseEntity(
            Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {

        if (body instanceof ProblemDetail problemDetail && !hasCode(problemDetail)) {
            problemDetail.setProperty(CODE, fallbackCode(statusCode).getCode());
            problemDetail.setProperty(TIMESTAMP, Instant.now());
        }
        return super.createResponseEntity(body, headers, statusCode, request);
    }

    // ---------------------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------------------

    private ResponseEntity<Object> validationResponse(
            Exception ex, List<FieldViolation> violations, HttpHeaders headers, WebRequest request) {

        ErrorCode errorCode = ErrorCode.VALIDATION_FAILED;
        ProblemDetail body = problem(errorCode, errorCode.getMessageTemplate());
        body.setProperty(ERRORS, violations);
        return handleExceptionInternal(ex, body, headers, errorCode.getStatus(), request);
    }

    private static ProblemDetail problem(ErrorCode errorCode, String detail) {
        ProblemDetail problemDetail = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), detail);
        problemDetail.setProperty(CODE, errorCode.getCode());
        problemDetail.setProperty(TIMESTAMP, Instant.now());
        return problemDetail;
    }

    private static boolean hasCode(ProblemDetail problemDetail) {
        Map<String, Object> properties = problemDetail.getProperties();
        return properties != null && properties.containsKey(CODE);
    }

    private static ErrorCode fallbackCode(HttpStatusCode status) {
        if (status.is5xxServerError()) {
            return ErrorCode.INTERNAL_ERROR;
        }
        return switch (status.value()) {
            case 404 -> ErrorCode.ROUTE_NOT_FOUND;
            case 405 -> ErrorCode.METHOD_NOT_ALLOWED;
            default -> ErrorCode.INVALID_REQUEST;
        };
    }
}
