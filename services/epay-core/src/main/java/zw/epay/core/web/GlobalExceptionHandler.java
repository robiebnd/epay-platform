package zw.epay.core.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.CannotAcquireLockException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.PessimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Every error is an RFC 9457 problem document ({@code application/problem+json}) with a stable,
 * documented {@code code}, the HTTP {@code status}, a human {@code title} and the {@code request_id}.
 *
 * <p>Domain code signals errors with exception messages that are error codes
 * ({@code INSUFFICIENT_FUNDS}). Anything else (an internal message, a stack detail) is never sent
 * to the client: it becomes a generic code and is logged with the request ID. The legacy
 * {@code error} member is kept so existing clients keep working.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);
    private static final Pattern CODE = Pattern.compile("^[A-Z][A-Z0-9_]{2,80}$");
    private static final MediaType PROBLEM = MediaType.parseMediaType("application/problem+json");
    static final String DOCS = "https://docs.epay.co.zw/errors/";

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, Object>> badRequest(IllegalArgumentException e, HttpServletRequest request) {
        String code = codeOr(e.getMessage(), "INVALID_REQUEST");
        HttpStatus status = code.endsWith("_NOT_FOUND") ? HttpStatus.NOT_FOUND : HttpStatus.BAD_REQUEST;
        return problem(status, code, request);
    }

    @ExceptionHandler(IllegalStateException.class)
    ResponseEntity<Map<String, Object>> conflict(IllegalStateException e, HttpServletRequest request) {
        String code = codeOr(e.getMessage(), null);
        if (code == null) {
            return unexpected(e, request);
        }
        return problem(HttpStatus.CONFLICT, code, request);
    }

    @ExceptionHandler({ObjectOptimisticLockingFailureException.class, PessimisticLockingFailureException.class,
            CannotAcquireLockException.class})
    ResponseEntity<Map<String, Object>> concurrent(RuntimeException e, HttpServletRequest request) {
        log.info("Concurrent update on {}: {}", request.getRequestURI(), e.toString());
        return problem(HttpStatus.CONFLICT, "CONCURRENT_UPDATE", request);
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    ResponseEntity<Map<String, Object>> integrity(DataIntegrityViolationException e, HttpServletRequest request) {
        log.warn("Data integrity violation on {}: {}", request.getRequestURI(), e.getMostSpecificCause().toString());
        return problem(HttpStatus.CONFLICT, "CONFLICT", request);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MethodArgumentNotValidException.class,
            MethodArgumentTypeMismatchException.class, MissingServletRequestParameterException.class})
    ResponseEntity<Map<String, Object>> invalidBody(Exception e, HttpServletRequest request) {
        return problem(HttpStatus.BAD_REQUEST, "INVALID_REQUEST", request);
    }

    @ExceptionHandler(MissingRequestHeaderException.class)
    ResponseEntity<Map<String, Object>> missingHeader(MissingRequestHeaderException e, HttpServletRequest request) {
        String code = e.getHeaderName().toUpperCase(Locale.ROOT).replace('-', '_') + "_REQUIRED";
        return problem(HttpStatus.BAD_REQUEST, codeOr(code, "HEADER_REQUIRED"), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Map<String, Object>> forbidden(AccessDeniedException e, HttpServletRequest request) {
        return problem(HttpStatus.FORBIDDEN, "FORBIDDEN", request);
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<Map<String, Object>> noRoute(NoResourceFoundException e, HttpServletRequest request) {
        return problem(HttpStatus.NOT_FOUND, "ROUTE_NOT_FOUND", request);
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<Map<String, Object>> method(HttpRequestMethodNotSupportedException e, HttpServletRequest request) {
        return problem(HttpStatus.METHOD_NOT_ALLOWED, "METHOD_NOT_ALLOWED", request);
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<Map<String, Object>> mediaType(HttpMediaTypeNotSupportedException e, HttpServletRequest request) {
        return problem(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "UNSUPPORTED_MEDIA_TYPE", request);
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<Map<String, Object>> unexpected(Exception e, HttpServletRequest request) {
        log.error("Unhandled error on {} {} (request {})", request.getMethod(), request.getRequestURI(),
                RequestIdFilter.current(request), e);
        return problem(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", request);
    }

    static String codeOr(String message, String fallback) {
        return message != null && CODE.matcher(message).matches() ? message : fallback;
    }

    static String title(String code) {
        String words = code.toLowerCase(Locale.ROOT).replace('_', ' ');
        return Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }

    private static ResponseEntity<Map<String, Object>> problem(HttpStatus status, String code, HttpServletRequest request) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("type", DOCS + code.toLowerCase(Locale.ROOT));
        body.put("title", title(code));
        body.put("status", status.value());
        body.put("code", code);
        body.put("instance", request.getRequestURI());
        body.put("request_id", RequestIdFilter.current(request));
        body.put("error", code);
        body.put("timestamp", OffsetDateTime.now(ZoneOffset.UTC).toString());
        return ResponseEntity.status(status).contentType(PROBLEM).body(body);
    }
}
