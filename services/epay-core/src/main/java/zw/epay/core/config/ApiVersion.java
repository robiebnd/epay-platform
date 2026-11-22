package zw.epay.core.config;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;

/**
 * Dated API versions, sent by clients in the {@code E-Pay-Version} header (for example
 * {@code 2026-11-01}). Breaking changes only apply to clients that opt in to a version at or after
 * the change, so existing integrations keep working until they upgrade.
 */
public final class ApiVersion {

    public static final String HEADER = "E-Pay-Version";

    /** From this version, monetary amounts are JSON strings ("125.50") instead of JSON numbers. */
    public static final LocalDate STRING_AMOUNTS = LocalDate.of(2026, 11, 1);

    /** The newest version; returned to clients that do not send one, for discovery. */
    public static final LocalDate LATEST = STRING_AMOUNTS;

    private ApiVersion() {
    }

    /** The version of the current request, or null when none was sent or outside a request. */
    public static LocalDate current() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return null;
        }
        return parse(attributes.getRequest());
    }

    static LocalDate parse(HttpServletRequest request) {
        String value = request.getHeader(HEADER);
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new IllegalArgumentException("INVALID_API_VERSION");
        }
    }

    public static boolean atLeast(LocalDate version) {
        LocalDate current = current();
        return current != null && !current.isBefore(version);
    }
}
