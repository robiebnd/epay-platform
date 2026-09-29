package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import zw.epay.core.domain.Wallet;
import zw.epay.core.domain.WalletBalance;
import zw.epay.core.domain.LedgerAccount;
import zw.epay.core.api.StatementResponse;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class StatementServiceTest {

    @Test
    void statementMapsLedgerRowsAndCurrentBalance() {
        WalletLookupRepository wallets = mock(WalletLookupRepository.class);
        WalletBalanceRepository balances = mock(WalletBalanceRepository.class);
        LedgerAccountRepository accounts = mock(LedgerAccountRepository.class);
        StatementRepository statements = mock(StatementRepository.class);

        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        UUID accountId = UUID.randomUUID();

        Wallet wallet = mock(Wallet.class);
        when(wallet.getId()).thenReturn(walletId);
        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(java.util.Optional.of(wallet));

        WalletBalance balance = mock(WalletBalance.class);
        when(balance.getLedgerBalance()).thenReturn(new BigDecimal("125.00"));
        when(balance.getAvailableBalance()).thenReturn(new BigDecimal("125.00"));
        when(balances.findByWalletIdForUpdate(walletId)).thenReturn(java.util.Optional.of(balance));

        LedgerAccount account = mock(LedgerAccount.class);
        when(account.getId()).thenReturn(accountId);
        when(accounts.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(java.util.Optional.of(account));

        StatementRepository.StatementRow row = mock(StatementRepository.StatementRow.class);
        when(row.getTransactionNumber()).thenReturn("TX-1");
        when(row.getTransactionType()).thenReturn("WALLET_TRANSFER");
        when(row.getStatus()).thenReturn("COMPLETED");
        when(row.getDirection()).thenReturn("CREDIT");
        when(row.getAmount()).thenReturn(new BigDecimal("100.00"));
        when(row.getCurrencyCode()).thenReturn("USD");
        when(row.getReference()).thenReturn("TEST");
        when(row.getDescription()).thenReturn("Wallet to wallet transfer");
        when(row.getCreatedAt()).thenReturn(OffsetDateTime.now());

        when(statements.findStatement(eq(accountId), any(PageRequest.class)))
                .thenReturn(new PageImpl<>(List.of(row), PageRequest.of(0, 25), 1));

        StatementResponse response = new StatementService(
                wallets, balances, accounts, statements
        ).getCustomerStatement(customerId, "USD", 0, 25);

        assertEquals("USD", response.currencyCode());
        assertEquals(new BigDecimal("125.00"), response.ledgerBalance());
        assertEquals(new BigDecimal("125.00"), response.availableBalance());
        assertEquals(1, response.entries().size());
        assertEquals("TX-1", response.entries().get(0).transactionNumber());
        assertEquals("CREDIT", response.entries().get(0).direction());
        assertFalse(response.hasNext());
    }
}
