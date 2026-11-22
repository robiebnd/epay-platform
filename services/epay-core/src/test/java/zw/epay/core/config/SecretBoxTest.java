package zw.epay.core.config;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class SecretBoxTest {

    private final String key = Base64.getEncoder().encodeToString(new byte[32]);

    @Test
    void roundTripsAndUsesFreshNonce() {
        SecretBox box = new SecretBox(key);
        String a = box.encrypt("whsec_abc");
        String b = box.encrypt("whsec_abc");
        assertNotEquals(a, b, "each encryption must use a new IV");
        assertEquals("whsec_abc", box.decrypt(a));
        assertFalse(a.contains("whsec_abc"));
    }

    @Test
    void tamperingIsDetected() {
        SecretBox box = new SecretBox(key);
        String sealed = box.encrypt("whsec_abc");
        // Flip one byte of the ciphertext body (after the 3-char "v1:" prefix and the 12-byte IV).
        byte[] raw = Base64.getDecoder().decode(sealed.substring(3));
        raw[20] ^= 0x01;
        String tampered = "v1:" + Base64.getEncoder().encodeToString(raw);
        assertThrows(IllegalStateException.class, () -> box.decrypt(tampered));
    }

    @Test
    void wrongKeyCannotDecrypt() {
        String sealed = new SecretBox(key).encrypt("whsec_abc");
        byte[] other = new byte[32];
        other[0] = 1;
        assertThrows(IllegalStateException.class,
                () -> new SecretBox(Base64.getEncoder().encodeToString(other)).decrypt(sealed));
    }

    @Test
    void rejectsShortKey() {
        assertThrows(IllegalStateException.class, () -> new SecretBox(Base64.getEncoder().encodeToString(new byte[16])));
    }
}
