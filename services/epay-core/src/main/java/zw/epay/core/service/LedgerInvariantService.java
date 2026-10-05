package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.repository.JournalLineRepository;
import zw.epay.core.repository.LedgerAccountRepository;
import zw.epay.core.repository.WalletBalanceRepository;
import java.util.UUID;

@Service
public class LedgerInvariantService {
    private final JournalLineRepository lines;
    private final LedgerAccountRepository accounts;
    private final WalletBalanceRepository balances;

    public LedgerInvariantService(JournalLineRepository lines, LedgerAccountRepository accounts,
                                  WalletBalanceRepository balances) {
        this.lines = lines;
        this.accounts = accounts;
        this.balances = balances;
    }

    @Transactional(readOnly = true)
    public void verifyWalletBalance(UUID customerId, UUID walletId, String currencyCode) {
        var balance = balances.findByWalletId(walletId)
                .orElseThrow(() -> new IllegalStateException("BALANCE_NOT_FOUND"));
        var account = accounts.findByOwnerIdAndCurrencyCode(customerId, currencyCode)
                .orElseThrow(() -> new IllegalStateException("LEDGER_ACCOUNT_NOT_FOUND"));

        var ledgerBalance = lines.calculateNetBalance(account.getId(), currencyCode);
        if (ledgerBalance.compareTo(balance.getLedgerBalance()) != 0) {
            throw new IllegalStateException("WALLET_LEDGER_BALANCE_MISMATCH");
        }
        if (balance.getAvailableBalance().compareTo(balance.getLedgerBalance()) > 0) {
            throw new IllegalStateException("AVAILABLE_BALANCE_EXCEEDS_LEDGER");
        }
    }
}
