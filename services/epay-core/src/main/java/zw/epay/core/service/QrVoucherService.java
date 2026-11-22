package zw.epay.core.service;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.*;
import zw.epay.core.domain.*;
import zw.epay.core.repository.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.List;

@Service
public class QrVoucherService {
    private static final String ESCROW_ACCOUNT = "EPAY-VOUCHER-ESCROW-USD";
    private final QrVoucherRepository vouchers;
    private final UserRepository users;
    private final CustomerRepository customers;
    private final WalletLookupRepository wallets;
    private final WalletBalanceRepository balances;
    private final LedgerAccountRepository accounts;
    private final LedgerPostingService ledger;
    private final TransactionPinService pins;
    private final PasswordEncoder passwords;

    public QrVoucherService(QrVoucherRepository vouchers, UserRepository users, CustomerRepository customers,
            WalletLookupRepository wallets, WalletBalanceRepository balances, LedgerAccountRepository accounts,
            LedgerPostingService ledger, TransactionPinService pins, PasswordEncoder passwords) {
        this.vouchers = vouchers; this.users = users; this.customers = customers; this.wallets = wallets;
        this.balances = balances; this.accounts = accounts; this.ledger = ledger; this.pins = pins;
        this.passwords = passwords;
    }

    @Transactional(noRollbackFor = TransactionPinRejectedException.class)
    public QrVoucherResponse create(String userNumber, String idempotencyKey, QrVoucherCreateRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100)
            throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
        if (request == null || request.amount() == null || request.amount().signum() <= 0
                || request.amount().scale() > 2) throw new IllegalArgumentException("INVALID_AMOUNT");
        if (!"USD".equals(request.currencyCode())) throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        validatePassword(request.password());
        int ttl = request.expiresInMinutes() == null ? 1440 : request.expiresInMinutes();
        if (ttl < 5 || ttl > 10080) throw new IllegalArgumentException("VOUCHER_EXPIRY_MUST_BE_5_TO_10080_MINUTES");

        Customer creator = customerForUser(userNumber);
        vouchers.lockIdempotencyKey(creator.getId() + ":" + idempotencyKey);
        pins.verify(creator.getUserId(), request.transactionPin());
        var prior = vouchers.findByCreatorCustomerIdAndIdempotencyKey(creator.getId(), idempotencyKey);
        if (prior.isPresent()) {
            QrVoucher v = prior.get();
            if (v.getAmount().compareTo(request.amount()) != 0 || !v.getCurrencyCode().equals(request.currencyCode())
                    || !passwords.matches(request.password(), v.getPasswordHash()))
                throw new IllegalArgumentException("IDEMPOTENCY_KEY_REUSED");
            return response(v);
        }
        Wallet source = wallets.findByOwnerIdAndCurrencyCode(creator.getId(), "USD")
                .orElseThrow(() -> new IllegalArgumentException("SOURCE_WALLET_NOT_FOUND"));
        WalletBalance balance = balances.findByWalletIdForUpdate(source.getId())
                .orElseThrow(() -> new IllegalArgumentException("SOURCE_BALANCE_NOT_FOUND"));
        balance.debit(request.amount());

        UUID sourceAccount = accounts.findByOwnerIdAndCurrencyCode(creator.getId(), "USD")
                .orElseThrow(() -> new IllegalArgumentException("SOURCE_LEDGER_ACCOUNT_NOT_FOUND")).getId();
        UUID escrowAccount = accounts.findByAccountNumber(ESCROW_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("VOUCHER_ESCROW_ACCOUNT_NOT_CONFIGURED")).getId();
        String reference = "VCH-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
        ledger.postBalanced("QR_VOUCHER_CREATE", reference, "Fund password-protected QR voucher", "VOUCHER",
                java.util.List.of(
                    new LedgerPostingService.PostingLine(sourceAccount, "DEBIT", request.amount()),
                    new LedgerPostingService.PostingLine(escrowAccount, "CREDIT", request.amount())
                ), "USD");

        String payload = "epay://voucher/" + reference;
        QrVoucher voucher = vouchers.save(new QrVoucher(reference, creator.getId(), request.amount(), "USD",
                passwords.encode(request.password()), payload, OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(ttl),
                idempotencyKey));
        return response(voucher);
    }

    @Transactional(noRollbackFor = InvalidVoucherPasswordException.class)
    public QrVoucherResponse claim(String userNumber, QrVoucherClaimRequest request) {
        if (request == null || request.voucherReference() == null || request.voucherReference().isBlank())
            throw new IllegalArgumentException("VOUCHER_REFERENCE_REQUIRED");
        Customer recipient = customerForUser(userNumber);
        QrVoucher voucher = vouchers.findByVoucherReferenceForUpdate(request.voucherReference())
                .orElseThrow(() -> new IllegalArgumentException("VOUCHER_NOT_FOUND"));
        if (!"ACTIVE".equals(voucher.getStatus())) throw new IllegalStateException("VOUCHER_NOT_ACTIVE");
        if (!voucher.getExpiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
            releaseToCreator(voucher, "QR_VOUCHER_EXPIRE");
            voucher.markExpired();
            return response(voucher);
        }
        if (voucher.getCreatorCustomerId().equals(recipient.getId()))
            throw new IllegalArgumentException("VOUCHER_CREATOR_CANNOT_CLAIM");
        if (request.password() == null || !passwords.matches(request.password(), voucher.getPasswordHash())) {
            voucher.failedPasswordAttempt();
            throw new InvalidVoucherPasswordException("INVALID_VOUCHER_PASSWORD");
        }

        Wallet destination = wallets.findByOwnerIdAndCurrencyCode(recipient.getId(), voucher.getCurrencyCode())
                .orElseThrow(() -> new IllegalArgumentException("RECIPIENT_WALLET_NOT_FOUND"));
        WalletBalance destinationBalance = balances.findByWalletIdForUpdate(destination.getId())
                .orElseThrow(() -> new IllegalArgumentException("RECIPIENT_BALANCE_NOT_FOUND"));
        UUID escrowAccount = accounts.findByAccountNumber(ESCROW_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("VOUCHER_ESCROW_ACCOUNT_NOT_CONFIGURED")).getId();
        UUID destinationAccount = accounts.findByOwnerIdAndCurrencyCode(recipient.getId(), voucher.getCurrencyCode())
                .orElseThrow(() -> new IllegalArgumentException("RECIPIENT_LEDGER_ACCOUNT_NOT_FOUND")).getId();

        ledger.postBalanced("QR_VOUCHER_CLAIM", voucher.getVoucherReference(), "Redeem password-protected QR voucher", "VOUCHER",
                java.util.List.of(
                    new LedgerPostingService.PostingLine(escrowAccount, "DEBIT", voucher.getAmount()),
                    new LedgerPostingService.PostingLine(destinationAccount, "CREDIT", voucher.getAmount())
                ), voucher.getCurrencyCode());
        destinationBalance.credit(voucher.getAmount());
        voucher.claim(recipient.getId());
        return response(voucher);
    }

    @Transactional
    public QrVoucherResponse cancel(String userNumber, String reference) {
        Customer actor = customerForUser(userNumber);
        QrVoucher voucher = vouchers.findByVoucherReferenceForUpdate(reference)
                .orElseThrow(() -> new IllegalArgumentException("VOUCHER_NOT_FOUND"));
        if (!voucher.getCreatorCustomerId().equals(actor.getId()))
            throw new IllegalArgumentException("VOUCHER_OWNER_REQUIRED");
        if (!"ACTIVE".equals(voucher.getStatus()) && !"LOCKED".equals(voucher.getStatus()))
            throw new IllegalStateException("VOUCHER_NOT_ACTIVE");
        if (!voucher.getExpiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
            releaseToCreator(voucher, "QR_VOUCHER_EXPIRE");
            voucher.markExpired();
            return response(voucher);
        }
        releaseToCreator(voucher, "QR_VOUCHER_CANCEL");
        voucher.markCancelled();
        return response(voucher);
    }

    private void releaseToCreator(QrVoucher voucher, String operation) {
        Wallet creatorWallet = wallets.findByOwnerIdAndCurrencyCode(voucher.getCreatorCustomerId(), voucher.getCurrencyCode())
                .orElseThrow(() -> new IllegalArgumentException("CREATOR_WALLET_NOT_FOUND"));
        WalletBalance creatorBalance = balances.findByWalletIdForUpdate(creatorWallet.getId())
                .orElseThrow(() -> new IllegalArgumentException("CREATOR_BALANCE_NOT_FOUND"));
        UUID escrowAccount = accounts.findByAccountNumber(ESCROW_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("VOUCHER_ESCROW_ACCOUNT_NOT_CONFIGURED")).getId();
        UUID creatorAccount = accounts.findByOwnerIdAndCurrencyCode(voucher.getCreatorCustomerId(), voucher.getCurrencyCode())
                .orElseThrow(() -> new IllegalArgumentException("CREATOR_LEDGER_ACCOUNT_NOT_FOUND")).getId();
        ledger.postBalanced(operation, voucher.getVoucherReference(), "Release QR voucher funds to creator", "VOUCHER",
                java.util.List.of(
                    new LedgerPostingService.PostingLine(escrowAccount, "DEBIT", voucher.getAmount()),
                    new LedgerPostingService.PostingLine(creatorAccount, "CREDIT", voucher.getAmount())
                ), voucher.getCurrencyCode());
        creatorBalance.credit(voucher.getAmount());
    }

    /**
     * Refund expired vouchers even when nobody opens the claim screen again.
     * Voucher rows are locked and their state is rechecked before posting, so
     * concurrent claims/cancellations cannot release the same escrow twice.
     */
    @Scheduled(fixedDelayString = "${epay.vouchers.expiry-sweep-ms:60000}")
    @Transactional
    public void refundExpiredVouchers() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        List<QrVoucher> due = vouchers.findTop100ByStatusInAndExpiresAtBeforeOrderByExpiresAtAsc(
                List.of("ACTIVE", "LOCKED"), now);
        for (QrVoucher candidate : due) {
            QrVoucher voucher = vouchers.findByVoucherReferenceForUpdate(candidate.getVoucherReference())
                    .orElse(null);
            if (voucher == null
                    || (!"ACTIVE".equals(voucher.getStatus()) && !"LOCKED".equals(voucher.getStatus()))
                    || voucher.getExpiresAt().isAfter(now)) {
                continue;
            }
            releaseToCreator(voucher, "QR_VOUCHER_EXPIRE");
            voucher.markExpired();
        }
    }

    @Transactional(readOnly = true)
    public List<QrVoucherResponse> history(String userNumber) {
        Customer creator = customerForUser(userNumber);
        return vouchers.findByCreatorCustomerIdOrderByCreatedAtDesc(creator.getId()).stream()
                .map(this::response).toList();
    }

    @Transactional(readOnly = true)
    public QrVoucherResponse get(String reference) {
        QrVoucher voucher = vouchers.findByVoucherReference(reference)
                .orElseThrow(() -> new IllegalArgumentException("VOUCHER_NOT_FOUND"));
        return response(voucher);
    }

    private Customer customerForUser(String userNumber) {
        IdentityUser user = users.findByUserNumber(userNumber)
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        return customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
    }

    private void validatePassword(String password) {
        if (password == null || password.length() < 8 || password.length() > 128
                || password.chars().allMatch(Character::isDigit))
            throw new IllegalArgumentException("VOUCHER_PASSWORD_MUST_BE_AT_LEAST_8_CHARACTERS_AND_NOT_NUMERIC_ONLY");
    }

    private QrVoucherResponse response(QrVoucher v) {
        return new QrVoucherResponse(v.getVoucherReference(), v.getAmount(), v.getCurrencyCode(),
                v.getStatus(), v.getQrPayload(), v.getExpiresAt(), v.getClaimedAt());
    }

    public static class InvalidVoucherPasswordException extends RuntimeException {
        public InvalidVoucherPasswordException(String message) { super(message); }
    }
}