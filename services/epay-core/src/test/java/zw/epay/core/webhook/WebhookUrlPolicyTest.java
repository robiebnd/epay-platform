package zw.epay.core.webhook;

import org.junit.jupiter.api.Test;

import java.net.InetAddress;

import static org.junit.jupiter.api.Assertions.*;

class WebhookUrlPolicyTest {

    private final WebhookUrlPolicy production = new WebhookUrlPolicy("production");
    private final WebhookUrlPolicy local = new WebhookUrlPolicy("local");

    @Test
    void acceptsPublicHttpsHost() {
        assertEquals("https://shop.example.com/hooks/epay",
                production.requireRegistrable("https://shop.example.com/hooks/epay"));
    }

    @Test
    void rejectsUnsafeUrlsInProduction() {
        assertRejected("http://shop.example.com/hook", "WEBHOOK_URL_MUST_BE_HTTPS");
        assertRejected("https://169.254.169.254/latest/meta-data", "WEBHOOK_URL_HOST_NOT_ALLOWED");
        assertRejected("https://10.0.0.5/hook", "WEBHOOK_URL_HOST_NOT_ALLOWED");
        assertRejected("https://[::1]/hook", "WEBHOOK_URL_HOST_NOT_ALLOWED");
        assertRejected("https://localhost/hook", "WEBHOOK_URL_HOST_NOT_ALLOWED");
        assertRejected("https://db.internal/hook", "WEBHOOK_URL_HOST_NOT_ALLOWED");
        assertRejected("https://user:pass@shop.example.com/hook", "WEBHOOK_URL_CREDENTIALS_NOT_ALLOWED");
        assertRejected("https://shop.example.com:8443/hook", "WEBHOOK_URL_PORT_NOT_ALLOWED");
        assertRejected("ftp://shop.example.com/hook", "WEBHOOK_URL_MUST_BE_HTTPS");
        assertRejected("not a url", "WEBHOOK_URL_INVALID");
    }

    @Test
    void localDevelopmentMayUseHttpLocalhost() {
        assertDoesNotThrow(() -> local.requireRegistrable("http://localhost:3000/hook"));
    }

    @Test
    void classifiesAddresses() throws Exception {
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("127.0.0.1")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("10.1.2.3")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("172.16.0.1")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("192.168.1.1")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("169.254.169.254")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("100.64.0.1")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("0.0.0.0")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("::1")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("fd00::1")));
        assertFalse(WebhookUrlPolicy.isPublic(InetAddress.getByName("fe80::1")));
        assertTrue(WebhookUrlPolicy.isPublic(InetAddress.getByName("8.8.8.8")));
        assertTrue(WebhookUrlPolicy.isPublic(InetAddress.getByName("2001:4860:4860::8888")));
    }

    private void assertRejected(String url, String code) {
        var e = assertThrows(IllegalArgumentException.class, () -> production.requireRegistrable(url));
        assertEquals(code, e.getMessage(), url);
    }
}
