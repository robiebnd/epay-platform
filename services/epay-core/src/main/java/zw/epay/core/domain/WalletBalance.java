package zw.epay.core.domain;

import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;

@Entity
@Table(name="wallet_balances", schema="epay_wallet")
public class WalletBalance {

    @Id
    @Column(name="wallet_id")
    private UUID walletId;

    @Column(name="ledger_balance", nullable=false, precision=20, scale=6)
    private BigDecimal ledgerBalance = BigDecimal.ZERO;

    @Column(name="available_balance", nullable=false, precision=20, scale=6)
    private BigDecimal availableBalance = BigDecimal.ZERO;

    @Column(name="held_balance", nullable=false, precision=20, scale=6)
    private BigDecimal heldBalance = BigDecimal.ZERO;

    @Column(name="pending_balance", nullable=false, precision=20, scale=6)
    private BigDecimal pendingBalance = BigDecimal.ZERO;

    @Version
    private long version;

    @Column(name="updated_at", nullable=false)
    private OffsetDateTime updatedAt;

    protected WalletBalance() {}

    public WalletBalance(UUID walletId) {
        this.walletId = walletId;
    }

    @PrePersist
    @PreUpdate
    void timestamps() {
        if (updatedAt == null) {
            updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
        } else {
            updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
        }
    }

    public UUID getWalletId() {
        return walletId;
    }

    public BigDecimal getLedgerBalance() {
        return ledgerBalance;
    }

    public BigDecimal getAvailableBalance() {
        return availableBalance;
    }

    public void credit(BigDecimal a) {
        ledgerBalance = ledgerBalance.add(a);
        availableBalance = availableBalance.add(a);
        updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }

    public BigDecimal getHeldBalance() {
        return heldBalance;
    }

    /** Reserves funds: available goes down, held goes up, the ledger balance is unchanged. */
    public void hold(BigDecimal a) {
        requirePositive(a);
        if (availableBalance.compareTo(a) < 0) {
            throw new IllegalStateException("INSUFFICIENT_FUNDS");
        }
        availableBalance = availableBalance.subtract(a);
        heldBalance = heldBalance.add(a);
        updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }

    /** Returns reserved funds to available. */
    public void releaseHold(BigDecimal a) {
        requirePositive(a);
        if (heldBalance.compareTo(a) < 0) {
            throw new IllegalStateException("HOLD_EXCEEDS_HELD_BALANCE");
        }
        heldBalance = heldBalance.subtract(a);
        availableBalance = availableBalance.add(a);
        updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }

    /** Spends reserved funds: the caller posts the matching ledger debit in the same transaction. */
    public void captureHold(BigDecimal a) {
        requirePositive(a);
        if (heldBalance.compareTo(a) < 0 || ledgerBalance.compareTo(a) < 0) {
            throw new IllegalStateException("HOLD_EXCEEDS_HELD_BALANCE");
        }
        heldBalance = heldBalance.subtract(a);
        ledgerBalance = ledgerBalance.subtract(a);
        updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }

    private static void requirePositive(BigDecimal a) {
        if (a == null || a.signum() <= 0) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
    }

    public void debit(BigDecimal a) {
        if (availableBalance.compareTo(a) < 0) {
            throw new IllegalStateException("INSUFFICIENT_FUNDS");
        }
        ledgerBalance = ledgerBalance.subtract(a);
        availableBalance = availableBalance.subtract(a);
        updatedAt = OffsetDateTime.now(java.time.ZoneOffset.UTC);
    }
}
