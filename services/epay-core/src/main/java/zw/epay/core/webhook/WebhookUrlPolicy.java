package zw.epay.core.webhook;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.Inet6Address;
import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;
import java.util.Locale;
import java.util.Set;

/**
 * Decides which URLs the platform may send webhooks to (server-side request forgery protection).
 *
 * <p>Endpoints must be HTTPS on the default port, with a public host name (no IP literals, no
 * credentials in the URL). At send time every resolved address must be public: loopback, private
 * (RFC 1918 / ULA), link-local (including cloud metadata at 169.254.169.254), CGNAT, multicast and
 * unspecified addresses are refused, so a DNS record cannot later point a merchant endpoint at
 * internal infrastructure. In local, test and CI environments plain HTTP and local hosts are allowed for testing.
 */
@Component
public class WebhookUrlPolicy {

    private static final Set<String> RELAXED_ENVIRONMENTS = Set.of("local", "test", "ci");

    private final boolean relaxed;

    public WebhookUrlPolicy(@Value("${epay.environment:local}") String environment) {
        this.relaxed = RELAXED_ENVIRONMENTS.contains(environment == null ? "" : environment.toLowerCase(Locale.ROOT));
    }

    /** Validates a URL a merchant wants to register. Returns the normalised URL. */
    public String requireRegistrable(String raw) {
        URI uri = parse(raw);
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
        if (!"https".equals(scheme) && !(relaxed && "http".equals(scheme))) {
            throw new IllegalArgumentException("WEBHOOK_URL_MUST_BE_HTTPS");
        }
        if (uri.getUserInfo() != null) {
            throw new IllegalArgumentException("WEBHOOK_URL_CREDENTIALS_NOT_ALLOWED");
        }
        String host = uri.getHost();
        if (host == null || host.isBlank()) {
            throw new IllegalArgumentException("WEBHOOK_URL_INVALID");
        }
        if (!relaxed) {
            if (uri.getPort() != -1 && uri.getPort() != 443) {
                throw new IllegalArgumentException("WEBHOOK_URL_PORT_NOT_ALLOWED");
            }
            if (isIpLiteral(host) || "localhost".equalsIgnoreCase(host) || host.toLowerCase(Locale.ROOT).endsWith(".local")
                    || host.toLowerCase(Locale.ROOT).endsWith(".internal") || !host.contains(".")) {
                throw new IllegalArgumentException("WEBHOOK_URL_HOST_NOT_ALLOWED");
            }
        }
        if (raw.length() > 500) {
            throw new IllegalArgumentException("WEBHOOK_URL_TOO_LONG");
        }
        return uri.toString();
    }

    /** Checks, immediately before sending, that the host resolves only to public addresses. */
    public URI requireDeliverable(String raw) {
        URI uri = URI.create(requireRegistrable(raw));
        if (relaxed) {
            return uri;
        }
        try {
            InetAddress[] addresses = InetAddress.getAllByName(uri.getHost());
            for (InetAddress address : addresses) {
                if (!isPublic(address)) {
                    throw new IllegalArgumentException("WEBHOOK_URL_RESOLVES_TO_PRIVATE_ADDRESS");
                }
            }
        } catch (UnknownHostException e) {
            throw new IllegalArgumentException("WEBHOOK_URL_HOST_UNRESOLVABLE");
        }
        return uri;
    }

    static boolean isPublic(InetAddress a) {
        if (a.isAnyLocalAddress() || a.isLoopbackAddress() || a.isLinkLocalAddress()
                || a.isSiteLocalAddress() || a.isMulticastAddress()) {
            return false;
        }
        byte[] b = a.getAddress();
        if (a instanceof Inet4Address) {
            int first = b[0] & 0xff, second = b[1] & 0xff;
            if (first == 0 || first >= 240) return false;                       // "this network", reserved
            if (first == 100 && second >= 64 && second <= 127) return false;    // CGNAT 100.64/10
            if (first == 192 && second == 0 && (b[2] & 0xff) == 0) return false; // 192.0.0.0/24
            if (first == 198 && (second == 18 || second == 19)) return false;   // benchmarking
            return true;
        }
        if (a instanceof Inet6Address) {
            int first = b[0] & 0xff;
            if ((first & 0xfe) == 0xfc) return false;                           // fc00::/7 unique local
            // IPv4-mapped (::ffff:a.b.c.d): judge the embedded IPv4 address.
            boolean mapped = true;
            for (int i = 0; i < 10; i++) mapped &= b[i] == 0;
            mapped &= (b[10] & 0xff) == 0xff && (b[11] & 0xff) == 0xff;
            if (mapped) {
                try {
                    return isPublic(InetAddress.getByAddress(new byte[]{b[12], b[13], b[14], b[15]}));
                } catch (UnknownHostException e) {
                    return false;
                }
            }
            return true;
        }
        return false;
    }

    private static boolean isIpLiteral(String host) {
        return host.matches("^[0-9.]+$") || host.contains(":") || host.startsWith("[");
    }

    private static URI parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new IllegalArgumentException("WEBHOOK_URL_REQUIRED");
        }
        try {
            URI uri = new URI(raw.trim());
            if (!uri.isAbsolute() || uri.getFragment() != null) {
                throw new IllegalArgumentException("WEBHOOK_URL_INVALID");
            }
            return uri;
        } catch (java.net.URISyntaxException e) {
            throw new IllegalArgumentException("WEBHOOK_URL_INVALID");
        }
    }
}
