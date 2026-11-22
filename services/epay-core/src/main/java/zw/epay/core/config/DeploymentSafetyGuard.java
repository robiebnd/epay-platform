package zw.epay.core.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Refuses to start a non-development deployment that still carries development defaults.
 *
 * <p>{@code epay.environment} names where the service runs. Only {@code local}, {@code test},
 * {@code ci} and {@code sandbox} may use the development JWT secret or the fixed development OTP.
 * Any other value (for example {@code pilot} or {@code production}) must supply a strong secret
 * and a real OTP delivery channel, or the application fails at startup.
 */
@Component
public class DeploymentSafetyGuard implements InitializingBean {

    static final String DEVELOPMENT_JWT_SECRET = "change-this-development-secret-to-a-long-random-value";
    static final Set<String> DEVELOPMENT_ENVIRONMENTS = Set.of("local", "test", "ci", "sandbox");
    static final int MIN_PRODUCTION_SECRET_LENGTH = 64;

    private static final Logger log = LoggerFactory.getLogger(DeploymentSafetyGuard.class);

    private final String environment;
    private final String jwtSecret;
    private final String otpDeliveryMode;
    private final String otpDevCode;
    private final String dataEncryptionKey;

    public DeploymentSafetyGuard(String environment, String jwtSecret, String otpDeliveryMode, String otpDevCode) {
        this(environment, jwtSecret, otpDeliveryMode, otpDevCode, "configured-in-test");
    }

    @org.springframework.beans.factory.annotation.Autowired
    public DeploymentSafetyGuard(
            @Value("${epay.environment:local}") String environment,
            @Value("${epay.jwt.secret:}") String jwtSecret,
            @Value("${epay.otp.delivery-mode:}") String otpDeliveryMode,
            @Value("${epay.otp.dev-code:}") String otpDevCode,
            @Value("${epay.data-encryption-key:}") String dataEncryptionKey) {
        this.dataEncryptionKey = dataEncryptionKey == null ? "" : dataEncryptionKey.trim();
        this.environment = environment == null ? "" : environment.trim().toLowerCase(Locale.ROOT);
        this.jwtSecret = jwtSecret == null ? "" : jwtSecret;
        this.otpDeliveryMode = otpDeliveryMode == null ? "" : otpDeliveryMode.trim().toLowerCase(Locale.ROOT);
        this.otpDevCode = otpDevCode == null ? "" : otpDevCode.trim();
    }

    @Override
    public void afterPropertiesSet() {
        List<String> problems = problems();
        if (DEVELOPMENT_ENVIRONMENTS.contains(environment)) {
            if (!problems.isEmpty()) {
                log.warn("Running in '{}' with development defaults: {}. Never deploy these settings.",
                        environment, problems);
            }
            return;
        }
        if (!problems.isEmpty()) {
            throw new IllegalStateException("UNSAFE_DEPLOYMENT_CONFIGURATION for environment '"
                    + environment + "': " + String.join("; ", problems));
        }
    }

    List<String> problems() {
        List<String> problems = new ArrayList<>();
        if (jwtSecret.isBlank() || DEVELOPMENT_JWT_SECRET.equals(jwtSecret)) {
            problems.add("EPAY_JWT_SECRET is missing or is the development default");
        } else if (jwtSecret.length() < MIN_PRODUCTION_SECRET_LENGTH) {
            problems.add("EPAY_JWT_SECRET must be at least " + MIN_PRODUCTION_SECRET_LENGTH + " characters");
        }
        if (otpDeliveryMode.isBlank() || "dev".equals(otpDeliveryMode) || "sandbox".equals(otpDeliveryMode)) {
            problems.add("EPAY_OTP_DELIVERY_MODE must be a real delivery channel");
        }
        if (!otpDevCode.isBlank()) {
            problems.add("EPAY_OTP_DEV_CODE must not be set");
        }
        if (dataEncryptionKey.isBlank()) {
            problems.add("EPAY_DATA_ENCRYPTION_KEY must be set (32 random bytes, base64)");
        }
        return problems;
    }
}
