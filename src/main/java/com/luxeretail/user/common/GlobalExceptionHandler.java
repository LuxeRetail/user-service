package com.luxeretail.user.common;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(software.amazon.awssdk.services.dynamodb.model.ConditionalCheckFailedException.class)
    public ResponseEntity<ApiError> handleConcurrentChange(Exception ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(Instant.now(), 409,
                "Conflict", "Record changed; read current data and retry", null));
    }

    @ExceptionHandler(software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException.class)
    public ResponseEntity<ApiError> handleTransaction(software.amazon.awssdk.services.dynamodb.model.TransactionCanceledException ex) {
        boolean conflict = !ex.cancellationReasons().isEmpty() && ex.cancellationReasons().stream().allMatch(reason ->
                java.util.Set.of("None", "ConditionalCheckFailed", "TransactionConflict").contains(reason.code()));
        return ResponseEntity.status(conflict ? HttpStatus.CONFLICT : HttpStatus.SERVICE_UNAVAILABLE)
                .body(new ApiError(Instant.now(), conflict ? 409 : 503, conflict ? "Conflict" : "Unavailable",
                        conflict ? "Record changed; read current data and retry" : "Persistence temporarily unavailable", null));
    }

    @ExceptionHandler(ApiException.class)
    public ResponseEntity<ApiError> handleApiException(ApiException ex) {
        HttpStatus status = ex.getStatus();
        return ResponseEntity.status(status)
                .body(new ApiError(Instant.now(), status.value(), status.getReasonPhrase(), ex.getMessage(), null));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        Map<String, String> errors = new LinkedHashMap<>();
        for (FieldError fieldError : ex.getBindingResult().getFieldErrors()) {
            errors.putIfAbsent(fieldError.getField(), fieldError.getDefaultMessage());
        }
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(new ApiError(Instant.now(), 400, "Validation Failed", "Request validation failed", errors));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(new ApiError(Instant.now(), 403, "Forbidden", ex.getMessage(), null));
    }

    @JsonInclude(JsonInclude.Include.NON_EMPTY)
    public record ApiError(
            Instant timestamp,
            int status,
            String error,
            String message,
            Map<String, String> fieldErrors
    ) {
    }
}
