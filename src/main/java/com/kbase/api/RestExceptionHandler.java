package com.kbase.api;

import java.util.Map;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.NoHandlerFoundException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class RestExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<Map<String, String>> handleValidation(MethodArgumentNotValidException ex) {
        String msg =
                ex.getBindingResult().getFieldErrors().stream()
                        .map(fe -> fe.getField() + ": " + fe.getDefaultMessage())
                        .collect(Collectors.joining("; "));
        return ResponseEntity.status(HttpStatus.BAD_REQUEST)
                .body(Map.of("code", "validation_failed", "message", msg));
    }

    /** No @RequestMapping / @GetMapping etc. matched (requires spring.mvc.throw-exception-if-no-handler-found). */
    @ExceptionHandler(NoHandlerFoundException.class)
    ResponseEntity<Map<String, String>> handleNoHandler(NoHandlerFoundException ex) {
        String path = ex.getRequestURL() != null ? ex.getRequestURL().toString() : "";
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "code", "not_found",
                        "message", "No handler for this request",
                        "path", path));
    }

    /** Static resource handler could not serve the path (Spring 6). */
    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Map<String, String>> handleNoResource(NoResourceFoundException ex) {
        String path = ex.getResourcePath();
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of(
                        "code", "not_found",
                        "message", "Resource not found",
                        "path", path != null ? path : ""));
    }

    /** Explicit HTTP status from code (e.g. ResponseStatusException); must run before {@link RuntimeException}. */
    @ExceptionHandler(ResponseStatusException.class)
    ResponseEntity<Map<String, String>> handleResponseStatus(ResponseStatusException ex) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String message = ex.getReason() != null ? ex.getReason() : status.getReasonPhrase();
        return ResponseEntity.status(status)
                .body(Map.of("code", status.name().toLowerCase(), "message", message));
    }

    /** Unhandled service/controller errors (unchecked). Avoid {@code Exception} here so framework 4xx/405 etc. stay correct. */
    @ExceptionHandler(RuntimeException.class)
    ResponseEntity<Map<String, String>> handleRuntime(RuntimeException ignored) {
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
                .body(Map.of("code", "internal_error", "message", "An unexpected error occurred"));
    }
}
