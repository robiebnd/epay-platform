package zw.epay.core.ledger;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Seals journals into a SHA-256 hash chain and verifies the ledger.
 *
 * <p>Sealing runs in the background (single sealer at a time via an advisory lock) and only seals
 * journals older than a settle window, so a journal whose transaction commits slightly later is not
 * skipped. Verification recomputes every seal and checks the accounting invariants: each currency's
 * journal lines sum to zero, no journal is unbalanced, and every wallet balance projection equals
 * its ledger account.
 */
@Service
public class LedgerIntegrityService {

    private static final Logger log = LoggerFactory.getLogger(LedgerIntegrityService.class);
    private static final long SEALER_LOCK_KEY = 0x6550_4159_5345_414CL; // "ePAYSEAL"

    private final JdbcTemplate jdbc;
    private final TransactionTemplate tx;
    private final int settleSeconds;
    private final int batchSize;

    public LedgerIntegrityService(JdbcTemplate jdbc,
                                  PlatformTransactionManager transactions,
                                  @Value("${epay.ledger.seal-settle-seconds:60}") int settleSeconds,
                                  @Value("${epay.ledger.seal-batch-size:500}") int batchSize) {
        this.jdbc = jdbc;
        this.tx = new TransactionTemplate(transactions);
        this.settleSeconds = settleSeconds;
        this.batchSize = batchSize;
    }

    @Scheduled(fixedDelayString = "${epay.ledger.seal-poll-ms:30000}")
    public void sealPoll() {
        try {
            // Called through a TransactionTemplate: a direct call to the @Transactional method from
            // inside this bean would bypass the proxy and run without a transaction, releasing the
            // advisory lock immediately and making the seal inserts non-atomic.
            OffsetDateTime cutoff = OffsetDateTime.now(ZoneOffset.UTC).minusSeconds(settleSeconds);
            tx.execute(status -> sealPending(cutoff));
        } catch (RuntimeException e) {
            log.error("Ledger sealing failed", e);
        }
    }

    /** Seals unsealed journals created before {@code cutoff}, in order. Returns how many were sealed. */
    @Transactional
    public int sealPending(OffsetDateTime cutoff) {
        Boolean locked = jdbc.queryForObject("select pg_try_advisory_xact_lock(?)", Boolean.class, SEALER_LOCK_KEY);
        if (!Boolean.TRUE.equals(locked)) {
            return 0; // another instance is sealing
        }
        List<Map<String, Object>> journals = jdbc.queryForList("""
                select j.id, j.journal_number, j.transaction_id, j.entry_type,
                       to_char(j.created_at at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as created_at
                from epay_ledger.journal_entries j
                where not exists (select 1 from epay_ledger.journal_seals s where s.journal_entry_id = j.id)
                  and j.created_at < ?
                order by j.created_at, j.id
                limit ?
                """, cutoff, batchSize);
        if (journals.isEmpty()) {
            return 0;
        }
        String previous = lastSealHash();
        for (Map<String, Object> j : journals) {
            UUID id = (UUID) j.get("id");
            String content = contentHash(j);
            String seal = JournalHasher.sealHash(previous, content);
            jdbc.update("insert into epay_ledger.journal_seals(journal_entry_id, content_hash, prev_seal_hash, seal_hash) values (?,?,?,?)",
                    id, content, previous, seal);
            previous = seal;
        }
        return journals.size();
    }

    @Scheduled(cron = "${epay.ledger.verify-cron:0 15 2 * * *}", zone = "UTC")
    public void nightlyVerification() {
        IntegrityReport report = tx.execute(status -> verify());
        if (report.healthy()) {
            log.info("Ledger integrity verified: {} seals, {} currencies balanced, {} wallets reconciled",
                    report.sealsVerified(), report.currenciesChecked(), report.walletsChecked());
        } else {
            log.error("LEDGER INTEGRITY FAILURE: {}", report.problems());
        }
    }

    /** Full verification. Read-only; safe to run at any time. */
    @Transactional(readOnly = true)
    public IntegrityReport verify() {
        List<String> problems = new ArrayList<>();

        // 1. Seal chain: recompute every content hash and link.
        List<Map<String, Object>> seals = jdbc.queryForList("""
                select s.seal_seq, s.content_hash, s.prev_seal_hash, s.seal_hash,
                       j.id, j.journal_number, j.transaction_id, j.entry_type,
                       to_char(j.created_at at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.US"Z"') as created_at
                from epay_ledger.journal_seals s
                join epay_ledger.journal_entries j on j.id = s.journal_entry_id
                order by s.seal_seq
                """);
        String previous = JournalHasher.GENESIS;
        for (Map<String, Object> s : seals) {
            String expectedContent = contentHash(s);
            if (!expectedContent.equals(s.get("content_hash"))) {
                problems.add("SEAL_CONTENT_MISMATCH journal=" + s.get("journal_number"));
            }
            if (!previous.equals(s.get("prev_seal_hash"))) {
                problems.add("SEAL_CHAIN_BROKEN at seq=" + s.get("seal_seq"));
            }
            String expectedSeal = JournalHasher.sealHash((String) s.get("prev_seal_hash"), (String) s.get("content_hash"));
            if (!expectedSeal.equals(s.get("seal_hash"))) {
                problems.add("SEAL_HASH_MISMATCH at seq=" + s.get("seal_seq"));
            }
            previous = (String) s.get("seal_hash");
        }

        // 2. Every currency balances to zero across the whole ledger.
        List<Map<String, Object>> currencies = jdbc.queryForList("""
                select currency_code,
                       sum(case when direction = 'DEBIT' then amount else -amount end) as net
                from epay_ledger.journal_lines group by currency_code
                """);
        for (Map<String, Object> c : currencies) {
            if (((BigDecimal) c.get("net")).signum() != 0) {
                problems.add("CURRENCY_OUT_OF_BALANCE " + c.get("currency_code") + " net=" + c.get("net"));
            }
        }

        // 3. No individual journal is unbalanced.
        jdbc.queryForList("""
                select j.journal_number from epay_ledger.journal_entries j
                join epay_ledger.journal_lines l on l.journal_entry_id = j.id
                group by j.id, j.journal_number
                having sum(case when l.direction = 'DEBIT' then l.amount else -l.amount end) <> 0
                """).forEach(r -> problems.add("JOURNAL_UNBALANCED " + r.get("journal_number")));

        // 4. Wallet projections equal the ledger.
        Integer wallets = jdbc.queryForObject("select count(*) from epay_wallet.wallet_balances", Integer.class);
        jdbc.queryForList("""
                select w.wallet_number, b.ledger_balance,
                       coalesce(sum(case when l.direction = 'CREDIT' then l.amount else -l.amount end), 0) as ledger
                from epay_wallet.wallets w
                join epay_wallet.wallet_balances b on b.wallet_id = w.id
                join epay_ledger.accounts a on a.owner_id = w.owner_id and a.currency_code = w.currency_code
                left join epay_ledger.journal_lines l on l.ledger_account_id = a.id
                group by w.id, w.wallet_number, b.ledger_balance
                having b.ledger_balance <> coalesce(sum(case when l.direction = 'CREDIT' then l.amount else -l.amount end), 0)
                """).forEach(r -> problems.add("WALLET_PROJECTION_MISMATCH " + r.get("wallet_number")
                + " projection=" + r.get("ledger_balance") + " ledger=" + r.get("ledger")));

        // 5. Held balances equal the sum of active holds, and available + held never exceeds ledger.
        jdbc.queryForList("""
                select w.wallet_number, b.held_balance, coalesce(sum(h.amount), 0) as holds
                from epay_wallet.wallets w
                join epay_wallet.wallet_balances b on b.wallet_id = w.id
                left join epay_wallet.wallet_holds h on h.wallet_id = w.id and h.status = 'ACTIVE'
                group by w.id, w.wallet_number, b.held_balance
                having b.held_balance <> coalesce(sum(h.amount), 0)
                """).forEach(r -> problems.add("HELD_BALANCE_MISMATCH " + r.get("wallet_number")
                + " held=" + r.get("held_balance") + " holds=" + r.get("holds")));
        jdbc.queryForList("""
                select w.wallet_number from epay_wallet.wallets w
                join epay_wallet.wallet_balances b on b.wallet_id = w.id
                where b.available_balance + b.held_balance <> b.ledger_balance
                """).forEach(r -> problems.add("AVAILABLE_PLUS_HELD_NOT_LEDGER " + r.get("wallet_number")));

        Integer unsealedOld = jdbc.queryForObject("""
                select count(*) from epay_ledger.journal_entries j
                where not exists (select 1 from epay_ledger.journal_seals s where s.journal_entry_id = j.id)
                  and j.created_at < now() - interval '1 hour'
                """, Integer.class);
        if (unsealedOld != null && unsealedOld > 0) {
            problems.add("UNSEALED_JOURNALS_OLDER_THAN_1H count=" + unsealedOld);
        }

        return new IntegrityReport(problems.isEmpty(), seals.size(), currencies.size(),
                wallets == null ? 0 : wallets, List.copyOf(problems), OffsetDateTime.now(ZoneOffset.UTC));
    }

    private String lastSealHash() {
        List<String> last = jdbc.queryForList(
                "select seal_hash from epay_ledger.journal_seals order by seal_seq desc limit 1", String.class);
        return last.isEmpty() ? JournalHasher.GENESIS : last.get(0);
    }

    private String contentHash(Map<String, Object> journal) {
        UUID id = (UUID) journal.get("id");
        List<JournalHasher.Line> lines = jdbc.query("""
                select ledger_account_id, direction, amount, currency_code
                from epay_ledger.journal_lines where journal_entry_id = ?
                """, (rs, n) -> new JournalHasher.Line(rs.getString(1), rs.getString(2), rs.getBigDecimal(3),
                rs.getString(4)), id);
        return JournalHasher.contentHash(id.toString(), (String) journal.get("journal_number"),
                journal.get("transaction_id").toString(), (String) journal.get("entry_type"),
                (String) journal.get("created_at"), lines);
    }

    public record IntegrityReport(boolean healthy, int sealsVerified, int currenciesChecked, int walletsChecked,
                                  List<String> problems, OffsetDateTime checkedAt) {}
}
