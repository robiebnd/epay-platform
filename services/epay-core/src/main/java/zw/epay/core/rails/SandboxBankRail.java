package zw.epay.core.rails;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Deterministic test bank rail. The cents of the amount pick the scenario, so every outcome the
 * real rails can produce can be tested end to end:
 *
 * <table>
 *   <tr><th>Cents</th><th>Behaviour</th></tr>
 *   <tr><td>.01</td><td>FAILED (ACCOUNT_CLOSED)</td></tr>
 *   <tr><td>.02</td><td>UNKNOWN (timeout); query returns SUCCEEDED from 60 s after initiation</td></tr>
 *   <tr><td>.03</td><td>UNKNOWN; query stays UNKNOWN for 20 min, then FAILED (exercises escalation)</td></tr>
 *   <tr><td>.04</td><td>PENDING; query returns SUCCEEDED</td></tr>
 *   <tr><td>other</td><td>SUCCEEDED</td></tr>
 * </table>
 *
 * Initiation is idempotent on the instruction reference. Only registered outside production.
 */
public class SandboxBankRail implements OutboundRail {

    public static final String CODE = "SANDBOX_BANK";

    private final Clock clock;
    private final Map<String, Entry> entries = new ConcurrentHashMap<>();

    public SandboxBankRail(Clock clock) {
        this.clock = clock;
    }

    private record Entry(Instruction instruction, String railReference, Instant initiatedAt) {}

    @Override
    public String code() {
        return CODE;
    }

    @Override
    public Capabilities capabilities() {
        return new Capabilities(Set.of("USD"), new BigDecimal("10000.00"), true);
    }

    @Override
    public Result initiate(Instruction instruction) {
        Entry entry = entries.computeIfAbsent(instruction.reference(), r -> new Entry(instruction,
                "SBX-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(),
                clock.instant()));
        return switch (scenario(entry.instruction().amount())) {
            case 1 -> Result.failed(entry.railReference(), "ACCOUNT_CLOSED");
            case 2, 3 -> Result.unknown(entry.railReference());
            case 4 -> Result.pending(entry.railReference());
            default -> Result.succeeded(entry.railReference());
        };
    }

    @Override
    public Result query(String reference) {
        Entry entry = entries.get(reference);
        if (entry == null) {
            // The rail has no record: the instruction never arrived, so no money moved.
            return Result.failed(null, "NOT_FOUND_AT_RAIL");
        }
        Duration age = Duration.between(entry.initiatedAt(), clock.instant());
        return switch (scenario(entry.instruction().amount())) {
            case 1 -> Result.failed(entry.railReference(), "ACCOUNT_CLOSED");
            case 2 -> age.compareTo(Duration.ofSeconds(60)) >= 0
                    ? Result.succeeded(entry.railReference()) : Result.unknown(entry.railReference());
            case 3 -> age.compareTo(Duration.ofMinutes(20)) >= 0
                    ? Result.failed(entry.railReference(), "REJECTED_BY_BENEFICIARY_BANK")
                    : Result.unknown(entry.railReference());
            default -> Result.succeeded(entry.railReference());
        };
    }

    @Override
    public List<StatementLine> statement(LocalDate day) {
        return entries.values().stream()
                .filter(e -> e.initiatedAt().atZone(ZoneOffset.UTC).toLocalDate().equals(day))
                .map(e -> new StatementLine(e.instruction().reference(), e.railReference(),
                        e.instruction().amount(), e.instruction().currency(), query(e.instruction().reference()).status()))
                .toList();
    }

    static int scenario(BigDecimal amount) {
        return amount.movePointRight(2).remainder(BigDecimal.valueOf(100)).intValue();
    }
}
