package zw.epay.core.transfer;

import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * Payment state machine v2 for money leaving the platform over an external rail.
 *
 * <pre>
 * CREATED ──► REQUIRES_ACTION ──► PROCESSING ──► SUCCEEDED
 *    │              │    │            │  │
 *    │              │    └► EXPIRED   │  └► FAILED
 *    │              └► CANCELLED      └► UNKNOWN ──► SUCCEEDED | FAILED
 *    └► PROCESSING / FAILED
 * </pre>
 *
 * UNKNOWN is never resolved by guessing: only a rail query or reconciliation can move it on.
 * Terminal states never change.
 */
public enum TransferStatus {
    CREATED, REQUIRES_ACTION, PROCESSING, UNKNOWN, SUCCEEDED, FAILED, EXPIRED, CANCELLED;

    private static final Map<TransferStatus, Set<TransferStatus>> ALLOWED = Map.of(
            CREATED, EnumSet.of(REQUIRES_ACTION, PROCESSING, FAILED),
            REQUIRES_ACTION, EnumSet.of(PROCESSING, EXPIRED, CANCELLED, FAILED),
            PROCESSING, EnumSet.of(SUCCEEDED, FAILED, UNKNOWN),
            UNKNOWN, EnumSet.of(SUCCEEDED, FAILED),
            SUCCEEDED, EnumSet.noneOf(TransferStatus.class),
            FAILED, EnumSet.noneOf(TransferStatus.class),
            EXPIRED, EnumSet.noneOf(TransferStatus.class),
            CANCELLED, EnumSet.noneOf(TransferStatus.class));

    public boolean canMoveTo(TransferStatus next) {
        return ALLOWED.get(this).contains(next);
    }

    public boolean isTerminal() {
        return ALLOWED.get(this).isEmpty();
    }
}
