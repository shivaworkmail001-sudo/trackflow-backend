package com.trackflow.exception;

import com.trackflow.dto.ErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.*;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

import java.time.Instant;
import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ErrorResponse> handleApi(ApiException ex, HttpServletRequest request) {
        return ResponseEntity.status(ex.getStatus()).body(new ErrorResponse(Instant.now(), ex.getStatus().value(),
                ex.getCode(), ex.getMessage(), request.getRequestURI(), ex.getFieldErrors()));
    }

    /** Two requests created the same unique value at the same moment. */
    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<ErrorResponse> handleDataConflict(HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "DATA_CONFLICT",
                "The data conflicts with an existing record. Reload and try again.", request.getRequestURI());
    }

    @ExceptionHandler(OptimisticLockingFailureException.class)
    ResponseEntity<ErrorResponse> handleConcurrentChange(HttpServletRequest request) {
        return build(HttpStatus.CONFLICT, "CONCURRENT_UPDATE",
                "The order was changed by someone else. Reload and try again.", request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ErrorResponse> handleUnexpected(Exception ex, HttpServletRequest request) {
        log.error("Unexpected error on {}", request.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Something went wrong",
                request.getRequestURI());
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException ex, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<ErrorResponse.FieldError> fields = ex.getBindingResult().getFieldErrors().stream()
                .map(e -> new ErrorResponse.FieldError(e.getField(),
                        e.isBindingFailure() ? "has an invalid value" : e.getDefaultMessage()))
                .toList();
        ErrorResponse body = new ErrorResponse(Instant.now(), 400, "VALIDATION_FAILED",
                "Request validation failed", path(request), fields);
        return ResponseEntity.badRequest().body(body);
    }

    /** Puts every built-in Spring MVC error (bad JSON, wrong method, ...) into the same format. */
    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception ex, Object ignored, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        HttpStatus httpStatus = HttpStatus.valueOf(status.value());
        String message = httpStatus.getReasonPhrase();
        if (ex instanceof MethodArgumentTypeMismatchException mismatch) {
            message = "Invalid value for '" + mismatch.getName() + "'";
        } else if (httpStatus == HttpStatus.BAD_REQUEST) {
            message = "The request could not be read";
        }
        ErrorResponse body = new ErrorResponse(Instant.now(), status.value(), httpStatus.name(), message,
                path(request), List.of());
        return ResponseEntity.status(status).headers(headers).body(body);
    }

    private static String path(WebRequest request) {
        return ((ServletWebRequest) request).getRequest().getRequestURI();
    }

    private static ResponseEntity<ErrorResponse> build(HttpStatus status, String code, String message, String path) {
        return ResponseEntity.status(status)
                .body(new ErrorResponse(Instant.now(), status.value(), code, message, path, List.of()));
    }
}
