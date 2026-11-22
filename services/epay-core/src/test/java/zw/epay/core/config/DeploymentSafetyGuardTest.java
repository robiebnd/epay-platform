package zw.epay.core.config;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeploymentSafetyGuardTest {

    private static final String STRONG = "x".repeat(64);

    @Test
    void localEnvironmentMayUseDevelopmentDefaults() {
        var guard = new DeploymentSafetyGuard("local", DeploymentSafetyGuard.DEVELOPMENT_JWT_SECRET, "dev", "123456");
        assertDoesNotThrow(guard::afterPropertiesSet);
    }

    @Test
    void productionRefusesDevelopmentSecret() {
        var guard = new DeploymentSafetyGuard("production", DeploymentSafetyGuard.DEVELOPMENT_JWT_SECRET, "twilio", "");
        var error = assertThrows(IllegalStateException.class, guard::afterPropertiesSet);
        assertTrue(error.getMessage().contains("EPAY_JWT_SECRET"));
    }

    @Test
    void pilotRefusesShortSecret() {
        var guard = new DeploymentSafetyGuard("pilot", "a".repeat(40), "twilio", "");
        assertThrows(IllegalStateException.class, guard::afterPropertiesSet);
    }

    @Test
    void productionRefusesDevOtp() {
        var guard = new DeploymentSafetyGuard("production", STRONG, "dev", "");
        var error = assertThrows(IllegalStateException.class, guard::afterPropertiesSet);
        assertTrue(error.getMessage().contains("EPAY_OTP_DELIVERY_MODE"));
    }

    @Test
    void productionRefusesFixedOtpCode() {
        var guard = new DeploymentSafetyGuard("production", STRONG, "twilio", "123456");
        assertThrows(IllegalStateException.class, guard::afterPropertiesSet);
    }

    @Test
    void productionStartsWithStrongConfiguration() {
        var guard = new DeploymentSafetyGuard("production", STRONG, "twilio", "");
        assertDoesNotThrow(guard::afterPropertiesSet);
    }
}
