package com.tomato.live.common;

import java.util.*;
import org.slf4j.*;
import org.springframework.http.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(ApiException.class)
    ResponseEntity<ApiError> api(ApiException e) {
        return ResponseEntity.status(e.status).body(ApiError.of(e.code, e.getMessage()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> denied(AccessDeniedException e) {
        return ResponseEntity.status(403).body(ApiError.of("FORBIDDEN", "You are not allowed to do this"));
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> unknown(Exception e) {
        log.error("Unhandled error", e);
        return ResponseEntity.status(500).body(ApiError.of("INTERNAL_ERROR", "Something went wrong"));
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception e, Object body, HttpHeaders headers,
                                                             HttpStatusCode status, WebRequest request) {
        Map<String, String> details = new LinkedHashMap<>();
        if (e instanceof MethodArgumentNotValidException v) {
            v.getBindingResult().getFieldErrors()
                    .forEach(f -> details.put(f.getField(), f.getDefaultMessage()));
        }
        HttpStatus s = HttpStatus.valueOf(status.value());
        var error = new ApiError(new ApiError.Body(
                details.isEmpty() ? s.name() : "VALIDATION_ERROR", s.getReasonPhrase(), details));
        return new ResponseEntity<>(error, headers, status);
    }
}
