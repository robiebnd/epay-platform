package zw.epay.core.service;

/**
 * A rejected, expired, locked or mismatched one-time code. Verification methods declare
 * {@code noRollbackFor} this exception so failed attempts are committed and the attempt limit
 * actually locks the challenge.
 */
public class OtpRejectedException extends IllegalArgumentException {
    public OtpRejectedException(String code) {
        super(code);
    }
}
