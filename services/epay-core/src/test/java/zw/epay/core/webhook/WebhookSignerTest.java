package zw.epay.core.webhook;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WebhookSignerTest {

    private static final String SECRET = "whsec_test";
    private static final String BODY = "{\"id\":\"evt_1\",\"type\":\"payment.succeeded\"}";

    @Test
    void receiverCanVerifyFreshSignature() {
        String header = WebhookSigner.header(SECRET, 1_800_000_000L, BODY);
        assertTrue(header.startsWith("t=1800000000,v1="));
        assertTrue(WebhookSigner.verify(SECRET, header, BODY, 1_800_000_100L, 300));
    }

    @Test
    void tamperedBodyFails() {
        String header = WebhookSigner.header(SECRET, 1_800_000_000L, BODY);
        assertFalse(WebhookSigner.verify(SECRET, header, BODY.replace("evt_1", "evt_2"), 1_800_000_000L, 300));
    }

    @Test
    void wrongSecretFails() {
        String header = WebhookSigner.header(SECRET, 1_800_000_000L, BODY);
        assertFalse(WebhookSigner.verify("whsec_other", header, BODY, 1_800_000_000L, 300));
    }

    @Test
    void replayOutsideToleranceFails() {
        String header = WebhookSigner.header(SECRET, 1_800_000_000L, BODY);
        assertFalse(WebhookSigner.verify(SECRET, header, BODY, 1_800_000_301L, 300));
    }

    @Test
    void timestampIsPartOfTheSignedMessage() {
        String header = WebhookSigner.header(SECRET, 1_800_000_000L, BODY);
        String forged = header.replace("t=1800000000", "t=1800000999");
        assertFalse(WebhookSigner.verify(SECRET, forged, BODY, 1_800_000_999L, 300));
    }
}
