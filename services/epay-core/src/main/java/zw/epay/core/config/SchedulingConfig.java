package zw.epay.core.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Background jobs (outbox relay, webhook dispatch, expiry sweeps). On by default; tests turn it off
 * with {@code epay.scheduling.enabled=false} and drive the jobs directly so results are deterministic.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "epay.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
