package zw.epay.core.web;

import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;
import java.time.OffsetDateTime;

@RestControllerAdvice
public class GlobalExceptionHandler {
    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Problem> badRequest(IllegalArgumentException e){return ResponseEntity.badRequest().body(new Problem(e.getMessage(),OffsetDateTime.now()));}
    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<Problem> conflict(IllegalStateException e){return ResponseEntity.status(HttpStatus.CONFLICT).body(new Problem(e.getMessage(),OffsetDateTime.now()));}
    record Problem(String error,OffsetDateTime timestamp){}
}
