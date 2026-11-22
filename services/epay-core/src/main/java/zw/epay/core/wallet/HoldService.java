package zw.epay.core.wallet;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import zw.epay.core.domain.WalletBalance;
import zw.epay.core.domain.WalletHold;
import zw.epay.core.money.MoneyRules;
import zw.epay.core.repository.WalletBalanceRepository;
import zw.epay.core.repository.WalletHoldRepository;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

/**
 * Places, captures and releases wallet holds. Every change locks the wallet's balance row, so a hold
 * and any concurrent debit cannot both spend the same funds. Holds must be closed in the same
 * transaction as the business state change they belong to (the methods require one).
 *
 * <p>Invariant maintained: {@code held_balance = sum(active holds)} and
 * {@code available + held = ledger} for every wallet.
 */
@Service
public class HoldService {

    private static final Logger log = LoggerFactory.getLogger(HoldService.class);

    private final WalletHoldRepository holds;
    private final WalletBalanceRepository balances;
    private final TransactionTemplate tx;

    public HoldService(WalletHoldRepository holds, WalletBalanceRepository balances,
                       PlatformTransactionManager transactions) {
        this.holds = holds;
        this.balances = balances;
        this.tx = new TransactionTemplate(transactions);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public WalletHold place(UUID walletId, BigDecimal amount, String currencyCode, String reason,
                            String resourceReference, boolean autoExpire, OffsetDateTime expiresAt) {
        MoneyRules.requirePositive(amount, currencyCode);
        WalletBalance balance = balances.findByWalletIdForUpdate(walletId)
                .orElseThrow(() -> new IllegalStateException("BALANCE_NOT_FOUND"));
        balance.hold(amount);
        balances.save(balance);
        String reference = "HLD-" + UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase();
        return holds.save(new WalletHold(reference, walletId, amount, currencyCode, reason, resourceReference,
                autoExpire, expiresAt));
    }

    /** Spends the hold. The caller must post the ledger debit for the same amount in this transaction. */
    @Transactional(propagation = Propagation.MANDATORY)
    public WalletHold capture(UUID holdId) {
        WalletHold hold = lockActive(holdId);
        WalletBalance balance = balances.findByWalletIdForUpdate(hold.getWalletId())
                .orElseThrow(() -> new IllegalStateException("BALANCE_NOT_FOUND"));
        balance.captureHold(hold.getAmount());
        balances.save(balance);
        hold.close(WalletHold.CAPTURED);
        return holds.save(hold);
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public WalletHold release(UUID holdId, boolean expired) {
        WalletHold hold = lockActive(holdId);
        WalletBalance balance = balances.findByWalletIdForUpdate(hold.getWalletId())
                .orElseThrow(() -> new IllegalStateException("BALANCE_NOT_FOUND"));
        balance.releaseHold(hold.getAmount());
        balances.save(balance);
        hold.close(expired ? WalletHold.EXPIRED : WalletHold.RELEASED);
        return holds.save(hold);
    }

    /** Releases auto-expiring holds whose time has passed, one transaction per hold. */
    @Scheduled(fixedDelayString = "${epay.holds.sweep-ms:60000}")
    public void sweepPoll() {
        try {
            expireDue(OffsetDateTime.now(ZoneOffset.UTC));
        } catch (RuntimeException e) {
            log.error("Hold expiry sweep failed", e);
        }
    }

    public int expireDue(OffsetDateTime now) {
        List<UUID> due = tx.execute(s -> holds.findExpiredIds(now, PageRequest.of(0, 200)));
        int expired = 0;
        for (UUID id : due == null ? List.<UUID>of() : due) {
            Boolean done = tx.execute(s -> holds.findByIdForUpdate(id)
                    .filter(h -> WalletHold.ACTIVE.equals(h.getStatus()))
                    .map(h -> {
                        release(h.getId(), true);
                        return true;
                    }).orElse(false));
            if (Boolean.TRUE.equals(done)) expired++;
        }
        return expired;
    }

    private WalletHold lockActive(UUID holdId) {
        WalletHold hold = holds.findByIdForUpdate(holdId)
                .orElseThrow(() -> new IllegalStateException("HOLD_NOT_FOUND"));
        if (!WalletHold.ACTIVE.equals(hold.getStatus())) {
            throw new IllegalStateException("HOLD_NOT_ACTIVE");
        }
        return hold;
    }
}
