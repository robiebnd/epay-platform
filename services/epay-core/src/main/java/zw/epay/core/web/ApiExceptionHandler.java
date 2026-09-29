package zw.epay.core.web;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.OffsetDateTime;
import java.util.Map;

@RestControllerAdvice
public class ApiExceptionHandler {

    @ExceptionHandler(IllegalArgumentException.class)
    @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String, Object> badRequest(IllegalArgumentException ex) {
        return Map.of(
                "error", ex.getMessage() == null ? "BAD_REQUEST" : ex.getMessage(),
                "timestamp", OffsetDateTime.now()
        );
    }

    @ExceptionHandler(IllegalStateException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    public Map<String, Object> conflict(IllegalStateException ex) {
        return Map.of(
                "error", ex.getMessage() == null ? "CONFLICT" : ex.getMessage(),
                "timestamp", OffsetDateTime.now()
        );
    }
}
