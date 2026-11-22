package zw.epay.core.rails;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

/**
 * Contract every external payment rail adapter implements (bank, switch, mobile money).
 *
 * <ul>
 *   <li>{@link #initiate} must be idempotent on {@link Instruction#reference()}: sending the same
 *       reference twice never moves money twice.</li>
 *   <li>A timeout or ambiguous response is reported as {@link Status#UNKNOWN}, never as failure.
 *       The caller resolves it with {@link #query}.</li>
 *   <li>{@link #statement} feeds reconciliation.</li>
 * </ul>
 */
public interface OutboundRail {

    String code();

    Capabilities capabilities();

    Result initiate(Instruction instruction);

    Result query(String reference);

    List<StatementLine> statement(LocalDate day);

    enum Status {
        /** Money has definitely moved. */
        SUCCEEDED,
        /** Definitely not moved; safe to release funds. */
        FAILED,
        /** Accepted by the rail and still processing; query later. */
        PENDING,
        /** Outcome not known (timeout, ambiguous response). Must be resolved, never assumed. */
        UNKNOWN
    }

    record Capabilities(Set<String> currencies, BigDecimal maxAmount, boolean supportsQuery) {}

    record Instruction(String reference, BigDecimal amount, String currency, String bankCode,
                       String accountNumber, String accountName, String narrative) {}

    record Result(Status status, String railReference, String failureCode) {
        public static Result succeeded(String ref) { return new Result(Status.SUCCEEDED, ref, null); }
        public static Result failed(String ref, String code) { return new Result(Status.FAILED, ref, code); }
        public static Result pending(String ref) { return new Result(Status.PENDING, ref, null); }
        public static Result unknown(String ref) { return new Result(Status.UNKNOWN, ref, null); }
    }

    record StatementLine(String reference, String railReference, BigDecimal amount, String currency, Status status) {}
}
