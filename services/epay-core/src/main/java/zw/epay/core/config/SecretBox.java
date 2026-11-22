package zw.epay.core.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;

/**
 * Authenticated encryption (AES-256-GCM) for secrets the platform must be able to read back, such
 * as merchant webhook signing secrets. The key is supplied by the deployment
 * ({@code EPAY_DATA_ENCRYPTION_KEY}, 32 bytes, base64). Ciphertext format:
 * {@code v1:<base64(iv || ciphertext+tag)>}.
 */
@Component
public class SecretBox {

    /** Development-only key material; DeploymentSafetyGuard refuses it outside local/test/ci/sandbox. */
    static final String DEVELOPMENT_KEY_MATERIAL = "epay-local-development-data-key";

    private static final String PREFIX = "v1:";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;

    private final SecretKeySpec key;
    private final SecureRandom random = new SecureRandom();

    public SecretBox(@Value("${epay.data-encryption-key:}") String base64Key) {
        this.key = new SecretKeySpec(keyBytes(base64Key), "AES");
    }

    static byte[] keyBytes(String base64Key) {
        if (base64Key == null || base64Key.isBlank()) {
            try {
                return MessageDigest.getInstance("SHA-256")
                        .digest(DEVELOPMENT_KEY_MATERIAL.getBytes(StandardCharsets.UTF_8));
            } catch (Exception e) {
                throw new IllegalStateException(e);
            }
        }
        byte[] bytes = Base64.getDecoder().decode(base64Key.trim());
        if (bytes.length != 32) {
            throw new IllegalStateException("EPAY_DATA_ENCRYPTION_KEY must be 32 bytes (base64)");
        }
        return bytes;
    }

    public String encrypt(String plaintext) {
        try {
            byte[] iv = new byte[IV_BYTES];
            random.nextBytes(iv);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.ENCRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, iv));
            byte[] sealed = cipher.doFinal(plaintext.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[iv.length + sealed.length];
            System.arraycopy(iv, 0, out, 0, iv.length);
            System.arraycopy(sealed, 0, out, iv.length, sealed.length);
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (Exception e) {
            throw new IllegalStateException("SECRET_ENCRYPTION_FAILED", e);
        }
    }

    public String decrypt(String ciphertext) {
        if (ciphertext == null || !ciphertext.startsWith(PREFIX)) {
            throw new IllegalStateException("SECRET_FORMAT_UNSUPPORTED");
        }
        try {
            byte[] in = Base64.getDecoder().decode(ciphertext.substring(PREFIX.length()));
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, key, new GCMParameterSpec(TAG_BITS, in, 0, IV_BYTES));
            return new String(cipher.doFinal(in, IV_BYTES, in.length - IV_BYTES), StandardCharsets.UTF_8);
        } catch (Exception e) {
            throw new IllegalStateException("SECRET_DECRYPTION_FAILED", e);
        }
    }
}
