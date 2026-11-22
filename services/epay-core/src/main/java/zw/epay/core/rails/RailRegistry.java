package zw.epay.core.rails;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * The rails this deployment may use. The sandbox bank rail is registered only in local, test, CI
 * and sandbox environments, so a production deployment can never send money to a simulator.
 */
@Component
public class RailRegistry {

    private static final Set<String> SANDBOX_ENVIRONMENTS = Set.of("local", "test", "ci", "sandbox");

    private final Map<String, OutboundRail> rails = new LinkedHashMap<>();

    public RailRegistry(@Value("${epay.environment:local}") String environment) {
        if (SANDBOX_ENVIRONMENTS.contains(environment == null ? "" : environment.toLowerCase(Locale.ROOT))) {
            register(new SandboxBankRail(Clock.systemUTC()));
        }
    }

    public final void register(OutboundRail rail) {
        rails.put(rail.code(), rail);
    }

    public Optional<OutboundRail> find(String code) {
        return Optional.ofNullable(rails.get(code));
    }

    public OutboundRail require(String code) {
        return find(code).orElseThrow(() -> new IllegalStateException("RAIL_NOT_AVAILABLE"));
    }

    /** The default rail for bank transfers in this environment. */
    public OutboundRail bankTransfers() {
        return rails.values().stream().findFirst().orElseThrow(() -> new IllegalStateException("RAIL_NOT_AVAILABLE"));
    }
}
