package zw.epay.core.ledger;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;

/**
 * Canonical hashing of a journal for the ledger seal chain. The canonical form is deterministic
 * (lines sorted, amounts normalised) so sealing and verification always agree.
 */
public final class JournalHasher {

    public static final String GENESIS = "0".repeat(64);

    private JournalHasher() {
    }

    public record Line(String accountId, String direction, BigDecimal amount, String currency) {}

    public static String contentHash(String journalId, String journalNumber, String transactionId,
                                     String entryType, String createdAt, List<Line> lines) {
        StringBuilder canonical = new StringBuilder()
                .append("journal|").append(journalId)
                .append('|').append(journalNumber)
                .append('|').append(transactionId)
                .append('|').append(entryType)
                .append('|').append(createdAt);
        lines.stream()
                .sorted(Comparator.comparing(Line::accountId).thenComparing(Line::direction)
                        .thenComparing(l -> normalise(l.amount())).thenComparing(Line::currency))
                .forEach(l -> canonical.append("\nline|").append(l.accountId())
                        .append('|').append(l.direction())
                        .append('|').append(normalise(l.amount()))
                        .append('|').append(l.currency()));
        return sha256(canonical.toString());
    }

    public static String sealHash(String previousSealHash, String contentHash) {
        return sha256(previousSealHash + "|" + contentHash);
    }

    static String normalise(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString();
    }

    static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }
}
