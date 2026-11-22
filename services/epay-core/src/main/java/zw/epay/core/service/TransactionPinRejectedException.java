package zw.epay.core.service;

/**
 * A rejected, missing or locked transaction PIN.
 *
 * <p>Money-moving methods declare {@code noRollbackFor = TransactionPinRejectedException.class} so
 * the failed-attempt counter written by {@link TransactionPinService#verify} is committed even
 * though the operation fails. For that to be safe, callers must verify the PIN before writing
 * anything else in the transaction.
 */
public class TransactionPinRejectedException extends IllegalArgumentException {
    public TransactionPinRejectedException(String code) {
        super(code);
    }
}
