package zw.epay.core.service;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.StatementEntryResponse;
import zw.epay.core.api.StatementResponse;
import zw.epay.core.domain.Wallet;
import zw.epay.core.domain.WalletBalance;
import zw.epay.core.repository.LedgerAccountRepository;
import zw.epay.core.repository.StatementRepository;
import zw.epay.core.repository.WalletBalanceRepository;
import zw.epay.core.repository.WalletLookupRepository;

import java.util.List;
import java.util.UUID;

@Service
public class StatementService {
    private final WalletLookupRepository wallets;
    private final WalletBalanceRepository balances;
    private final LedgerAccountRepository accounts;
    private final StatementRepository statements;

    public StatementService(
            WalletLookupRepository wallets,
            WalletBalanceRepository balances,
            LedgerAccountRepository accounts,
            StatementRepository statements) {
        this.wallets = wallets;
        this.balances = balances;
        this.accounts = accounts;
        this.statements = statements;
    }

    @Transactional(readOnly = true)
    public StatementResponse getCustomerStatement(UUID customerId, String currencyCode, int page, int size) {
        if (customerId == null) throw new IllegalArgumentException("CUSTOMER_REQUIRED");
        if (!"USD".equals(currencyCode)) throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        if (page < 0) throw new IllegalArgumentException("INVALID_PAGE");
        if (size < 1 || size > 100) throw new IllegalArgumentException("INVALID_PAGE_SIZE");

        Wallet wallet = wallets.findByOwnerIdAndCurrencyCode(customerId, currencyCode)
                .orElseThrow(() -> new IllegalArgumentException("WALLET_NOT_FOUND"));

        WalletBalance balance = balances.findByWalletId(wallet.getId())
                .orElseThrow(() -> new IllegalArgumentException("BALANCE_NOT_FOUND"));

        UUID accountId = accounts.findByOwnerIdAndCurrencyCode(customerId, currencyCode)
                .orElseThrow(() -> new IllegalArgumentException("LEDGER_ACCOUNT_NOT_FOUND"))
                .getId();

        var result = statements.findStatement(
                accountId,
                PageRequest.of(page, size)
        );

        List<StatementEntryResponse> entries = result.getContent().stream()
                .map(x -> new StatementEntryResponse(
                        x.getTransactionNumber(),
                        x.getTransactionType(),
                        x.getStatus(),
                        x.getDirection(),
                        x.getAmount(),
                        x.getCurrencyCode(),
                        x.getReference(),
                        x.getDescription(),
                        x.getCreatedAt() == null ? null : x.getCreatedAt().atOffset(java.time.ZoneOffset.UTC)))
                .toList();

        return new StatementResponse(
                currencyCode,
                balance.getLedgerBalance(),
                balance.getAvailableBalance(),
                entries,
                result.hasNext()
        );
    }
}
