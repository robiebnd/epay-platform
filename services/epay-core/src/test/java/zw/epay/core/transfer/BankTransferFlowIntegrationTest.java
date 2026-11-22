package zw.epay.core.transfer;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import zw.epay.core.api.FundingRequest;
import zw.epay.core.domain.WalletBalance;
import zw.epay.core.ledger.LedgerIntegrityService;
import zw.epay.core.rails.RailRegistry;
import zw.epay.core.rails.SandboxBankRail;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.repository.WalletBalanceRepository;
import zw.epay.core.repository.WalletLookupRepository;
import zw.epay.core.service.RegistrationService;
import zw.epay.core.service.SandboxFundingService;
import zw.epay.core.service.TransactionPinRejectedException;
import zw.epay.core.service.TransactionPinService;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;

import static org.junit.jupiter.api.Assertions.*;

/**
 * End-to-end wallet-to-bank transfers against PostgreSQL and the deterministic sandbox rail:
 * success, rail failure, unknown outcome resolved later, pending, idempotent replay, wrong PIN.
 */
@SpringBootTest
class BankTransferFlowIntegrationTest {

    @Autowired RegistrationService registration;
    @Autowired SandboxFundingService funding;
    @Autowired TransactionPinService pins;
    @Autowired PasswordEncoder encoder;
    @Autowired UserRepository users;
    @Autowired WalletLookupRepository wallets;
    @Autowired WalletBalanceRepository balances;
    @Autowired OutboundTransferService transfers;
    @Autowired RailRegistry rails;
    @Autowired LedgerIntegrityService integrity;
    @Autowired JdbcTemplate jdbc;

    static final class TestClock extends Clock {
        Instant now = Instant.now();
        @Override public ZoneId getZone() { return ZoneOffset.UTC; }
        @Override public Clock withZone(ZoneId zone) { return this; }
        @Override public Instant instant() { return now; }
    }

    private final TestClock railClock = new TestClock();
    private UUID customerId;
    private String userNumber;
    private UUID walletId;

    @BeforeEach
    void customerWithFunds() {
        rails.register(new SandboxBankRail(railClock));
        String phone = "+26377" + (1_000_000 + ThreadLocalRandom.current().nextInt(8_999_999));
        var registered = registration.register("Tendai", null, "Moyo", "Str0ng!Passw0rd#2026", "ZWE", "ZWE", phone, encoder);
        customerId = registered.customerId();
        userNumber = registered.userNumber();
        UUID userId = users.findByUserNumber(userNumber).orElseThrow().getId();
        pins.set(userId, "1357");
        funding.fund(customerId, new FundingRequest(new BigDecimal("500.00"), "USD", "test funding"), UUID.randomUUID().toString());
        walletId = wallets.findByOwnerIdAndCurrencyCode(customerId, "USD").orElseThrow().getId();
    }

    @Test
    void successfulTransferPostsBalancedJournalAndCapturesHold() {
        OutboundTransfer t = send("100.00", UUID.randomUUID().toString(), "1357");

        assertEquals(TransferStatus.SUCCEEDED, t.getStatus());
        assertEquals(0, new BigDecimal("1.00").compareTo(t.getFeeAmount()), "1% fee, min 0.50");
        assertBalance("399.00", "399.00", "0");
        assertNotNull(t.getLedgerTransactionId());
        assertEquals("CAPTURED", holdStatus(t));
        assertNoIntegrityProblemsForThisWallet();
    }

    @Test
    void railFailureReleasesTheHold() {
        OutboundTransfer t = send("50.01", UUID.randomUUID().toString(), "1357");

        assertEquals(TransferStatus.FAILED, t.getStatus());
        assertEquals("ACCOUNT_CLOSED", t.getFailureCode());
        assertBalance("500.00", "500.00", "0");
        assertEquals("RELEASED", holdStatus(t));
        assertNull(t.getLedgerTransactionId());
    }

    @Test
    void unknownOutcomeKeepsFundsHeldUntilTheRailAnswers() {
        OutboundTransfer t = send("20.02", UUID.randomUUID().toString(), "1357");

        assertEquals(TransferStatus.UNKNOWN, t.getStatus());
        assertBalance("500.00", "479.48", "20.52"); // 20.02 + 0.50 minimum fee held, ledger unchanged

        transfers.resolveDue(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1));
        assertEquals(TransferStatus.UNKNOWN, reload(t).getStatus(), "still unknown: the rail has not answered");

        railClock.now = railClock.now.plus(Duration.ofSeconds(61));
        transfers.resolveDue(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1));

        assertEquals(TransferStatus.SUCCEEDED, reload(t).getStatus());
        assertBalance("479.48", "479.48", "0");
        assertNoIntegrityProblemsForThisWallet();
    }

    @Test
    void pendingIsResolvedByQuery() {
        OutboundTransfer t = send("30.04", UUID.randomUUID().toString(), "1357");
        assertEquals(TransferStatus.PROCESSING, t.getStatus());

        transfers.resolveDue(OffsetDateTime.now(ZoneOffset.UTC).plusDays(1));

        assertEquals(TransferStatus.SUCCEEDED, reload(t).getStatus());
    }

    @Test
    void replayWithSameKeyDoesNotSendTwice() {
        String key = UUID.randomUUID().toString();
        OutboundTransfer first = send("10.00", key, "1357");
        OutboundTransfer second = send("10.00", key, "1357");

        assertEquals(first.getTransferReference(), second.getTransferReference());
        assertBalance("489.50", "489.50", "0"); // charged once: 10.00 + 0.50
        assertThrows(IllegalArgumentException.class, () -> send("11.00", key, "1357"));
    }

    @Test
    void wrongPinIsCountedEvenThoughTheTransferFails() {
        UUID userId = users.findByUserNumber(userNumber).orElseThrow().getId();
        assertThrows(TransactionPinRejectedException.class, () -> send("10.00", UUID.randomUUID().toString(), "0000"));
        assertThrows(TransactionPinRejectedException.class, () -> send("10.00", UUID.randomUUID().toString(), "0000"));

        Integer attempts = jdbc.queryForObject(
                "select failed_transaction_pin_attempts from epay_identity.users where id = ?", Integer.class, userId);
        assertEquals(2, attempts, "failed attempts must be committed so the lockout can trigger");
        assertBalance("500.00", "500.00", "0");
    }

    private OutboundTransfer send(String amount, String key, String pin) {
        return transfers.create(customerId, userNumber, new OutboundTransferStore.NewTransfer(new BigDecimal(amount),
                "USD", "CBZ", "1234567890", "Tendai Moyo", "rent"), key, pin);
    }

    private OutboundTransfer reload(OutboundTransfer t) {
        return transfers.get(customerId, t.getTransferReference());
    }

    private String holdStatus(OutboundTransfer t) {
        return jdbc.queryForObject("select status from epay_wallet.wallet_holds where id = ?", String.class, t.getHoldId());
    }

    private void assertBalance(String ledger, String available, String held) {
        WalletBalance b = balances.findByWalletId(walletId).orElseThrow();
        assertEquals(0, new BigDecimal(ledger).compareTo(b.getLedgerBalance()), "ledger " + b.getLedgerBalance());
        assertEquals(0, new BigDecimal(available).compareTo(b.getAvailableBalance()), "available " + b.getAvailableBalance());
        assertEquals(0, new BigDecimal(held).compareTo(b.getHeldBalance()), "held " + b.getHeldBalance());
    }

    private void assertNoIntegrityProblemsForThisWallet() {
        String walletNumber = wallets.findById(walletId).orElseThrow().getWalletNumber();
        var report = integrity.verify();
        assertTrue(report.problems().stream().noneMatch(p -> p.contains(walletNumber)), report.problems().toString());
    }

}
