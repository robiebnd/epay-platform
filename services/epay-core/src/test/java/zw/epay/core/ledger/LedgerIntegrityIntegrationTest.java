package zw.epay.core.ledger;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import zw.epay.core.service.LedgerPostingService;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Exercises the database-level ledger protections against real PostgreSQL. */
@SpringBootTest
class LedgerIntegrityIntegrationTest {

    @Autowired JdbcTemplate jdbc;
    @Autowired LedgerPostingService ledger;
    @Autowired LedgerIntegrityService integrity;

    @Test
    void postedJournalsCannotBeUpdatedOrDeleted() {
        var posted = post(new BigDecimal("12.34"));

        var update = assertThrows(Exception.class, () -> jdbc.update(
                "update epay_ledger.journal_lines set amount = 99 where journal_entry_id = ?", posted.journalEntryId()));
        assertTrue(rootMessage(update).contains("LEDGER_IMMUTABLE"), rootMessage(update));

        var delete = assertThrows(Exception.class, () -> jdbc.update(
                "delete from epay_ledger.journal_entries where id = ?", posted.journalEntryId()));
        assertTrue(rootMessage(delete).contains("LEDGER_IMMUTABLE"), rootMessage(delete));

        assertThrows(Exception.class, () -> jdbc.execute("truncate epay_ledger.journal_lines cascade"));
    }

    @Test
    void sealedChainVerifies() {
        post(new BigDecimal("5.00"));
        post(new BigDecimal("7.25"));

        int sealed = integrity.sealPending(OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(1));
        assertTrue(sealed >= 2, "new journals must be sealed");

        var report = integrity.verify();
        assertTrue(report.problems().stream().noneMatch(p -> p.startsWith("SEAL_")), report.problems().toString());
        assertTrue(report.sealsVerified() >= 2);

        Integer unsealed = jdbc.queryForObject("""
                select count(*) from epay_ledger.journal_entries j
                where not exists (select 1 from epay_ledger.journal_seals s where s.journal_entry_id = j.id)
                  and j.created_at < now()
                """, Integer.class);
        assertEquals(0, unsealed);
    }

    @Test
    void ledgerRejectsSubCentPosting() {
        var e = assertThrows(IllegalArgumentException.class, () -> post(new BigDecimal("1.001")));
        assertEquals("AMOUNT_PRECISION_EXCEEDED", e.getMessage());
    }

    private LedgerPostingService.PostedJournal post(BigDecimal amount) {
        UUID debit = account("TEST-DR");
        UUID credit = account("TEST-CR");
        return ledger.postBalanced("TEST", "integrity-test", "integrity test", "TEST",
                List.of(new LedgerPostingService.PostingLine(debit, "DEBIT", amount),
                        new LedgerPostingService.PostingLine(credit, "CREDIT", amount)),
                "USD");
    }

    private UUID account(String prefix) {
        UUID id = UUID.randomUUID();
        jdbc.update("""
                insert into epay_ledger.accounts(id, account_number, account_name, account_type, owner_type, owner_id, currency_code, status)
                values (?, ?, 'Integrity test', 'ASSET', 'SYSTEM', null, 'USD', 'ACTIVE')
                """, id, prefix + "-" + id.toString().substring(0, 8));
        return id;
    }

    private static String rootMessage(Throwable t) {
        while (t.getCause() != null) t = t.getCause();
        return String.valueOf(t.getMessage());
    }
}
