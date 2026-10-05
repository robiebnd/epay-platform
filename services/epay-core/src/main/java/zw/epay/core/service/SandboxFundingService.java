package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.FundingRequest;
import zw.epay.core.api.FundingResponse;
import zw.epay.core.domain.SandboxFunding;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.util.UUID;

@Service
public class SandboxFundingService {
    private static final String CURRENCY = "USD";
    private static final BigDecimal MAX_FUNDING = new BigDecimal("10000.00");
    private static final String SANDBOX_ACCOUNT = "SYS-SANDBOX-USD";

    private final WalletLookupRepository wallets;
    private final WalletBalanceRepository balances;
    private final LedgerAccountRepository accounts;
    private final SandboxFundingRepository fundings;
    private final LedgerPostingService ledger;
    private final LedgerTransactionRepository transactions;
    private final FinancialEventService events;
    private final LedgerInvariantService ledgerInvariants;

    public SandboxFundingService(
            WalletLookupRepository wallets,
            WalletBalanceRepository balances,
            LedgerAccountRepository accounts,
            SandboxFundingRepository fundings,
            LedgerPostingService ledger,
            LedgerTransactionRepository transactions,
            FinancialEventService events,
            LedgerInvariantService ledgerInvariants) {
        this.wallets = wallets;
        this.balances = balances;
        this.accounts = accounts;
        this.fundings = fundings;
        this.ledger = ledger;
        this.transactions = transactions;
        this.events = events;
        this.ledgerInvariants = ledgerInvariants;
    }

    @Transactional
    public FundingResponse fund(UUID customerId, FundingRequest request, String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
        }
        if (request == null) {
            throw new IllegalArgumentException("REQUEST_REQUIRED");
        }
        if (request.amount() == null || request.amount().signum() <= 0) {
            throw new IllegalArgumentException("INVALID_AMOUNT");
        }
        if (request.amount().compareTo(MAX_FUNDING) > 0) {
            throw new IllegalArgumentException("SANDBOX_FUNDING_LIMIT_EXCEEDED");
        }
        if (!CURRENCY.equals(request.currencyCode())) {
            throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        }

        fundings.lockIdempotencyKey(customerId + ":" + idempotencyKey);

        var wallet = wallets.findByOwnerIdAndCurrencyCode(customerId, CURRENCY)
                .orElseThrow(() -> new IllegalArgumentException("WALLET_NOT_FOUND"));

        var balance = balances.findByWalletIdForUpdate(wallet.getId())
                .orElseThrow(() -> new IllegalArgumentException("BALANCE_NOT_FOUND"));

        var existing = fundings.findByCustomerIdAndIdempotencyKey(customerId, idempotencyKey);
        if (existing.isPresent()) {
            var funding = existing.get();
            if (funding.getAmount().compareTo(request.amount()) != 0
                    || !funding.getCurrencyCode().equals(request.currencyCode())) {
                throw new IllegalArgumentException("IDEMPOTENCY_KEY_REUSED");
            }
            var tx = transactions.findById(funding.getTransactionId())
                    .orElseThrow(() -> new IllegalStateException("FUNDING_TRANSACTION_NOT_FOUND"));
            return new FundingResponse(
                    funding.getFundingNumber(), tx.getTransactionNumber(), "COMPLETED",
                    funding.getCurrencyCode(), funding.getAmount());
        }

        var customerAccount = accounts.findByOwnerIdAndCurrencyCode(customerId, CURRENCY)
                .orElseThrow(() -> new IllegalArgumentException("LEDGER_ACCOUNT_NOT_FOUND"));
        var sandboxAccount = accounts.findByAccountNumber(SANDBOX_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("SANDBOX_LEDGER_ACCOUNT_NOT_FOUND"));

        balance.credit(request.amount());

        var posted = ledger.post(
                "SANDBOX_FUNDING",
                request.reference(),
                "Sandbox wallet funding",
                "FUNDING",
                sandboxAccount.getId(),
                customerAccount.getId(),
                request.amount(),
                CURRENCY);

        var funding = fundings.save(new SandboxFunding(
                "FND-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16).toUpperCase(),
                customerId,
                wallet.getId(),
                request.amount(),
                CURRENCY,
                idempotencyKey,
                posted.transactionId()));
        events.record("SANDBOX_FUNDING_COMPLETED","SANDBOX_FUNDING",funding.getId(),customerId, "{\"fundingNumber\":\"" + funding.getFundingNumber() + "\",\"transactionNumber\":\"" + posted.transactionNumber() + "\",\"amount\":" + request.amount() + ",\"currency\":\"USD\"}");

        return new FundingResponse(
                funding.getFundingNumber(),
                posted.transactionNumber(),
                "COMPLETED",
                CURRENCY,
                request.amount());
    }

}
