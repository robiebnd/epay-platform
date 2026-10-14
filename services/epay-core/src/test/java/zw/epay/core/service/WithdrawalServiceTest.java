package zw.epay.core.service;

import org.junit.jupiter.api.Test;
import zw.epay.core.api.WithdrawalCreateRequest;
import zw.epay.core.domain.Customer;
import zw.epay.core.domain.LedgerAccount;
import zw.epay.core.domain.WithdrawalRequest;
import zw.epay.core.domain.Wallet;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class WithdrawalServiceTest {

    @Test
    void rejectsAmountsOutsideConfiguredSandboxBoundsBeforeAccessingWallet() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, mock(CashoutAgentRepository.class));

        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-1",
                new WithdrawalCreateRequest(new BigDecimal("0.99"), "USD", "1234", "AGT-1")));
        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-2",
                new WithdrawalCreateRequest(new BigDecimal("1000.01"), "USD", "1234", "AGT-1")));
        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-3",
                new WithdrawalCreateRequest(new BigDecimal("1.001"), "USD", "1234", "AGT-1")));

        verifyNoInteractions(users, customers, wallets, balances, accounts, withdrawals, ledger, pins);
    }

    @Test
    void idempotentReplayVerifiesPinAndDoesNotPostOrReserveFundsAgain() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);
        UUID agentId = UUID.randomUUID();
        var assignedAgent = mock(zw.epay.core.domain.CashoutAgent.class);
        when(assignedAgent.getId()).thenReturn(agentId);
        when(agents.findByAgentNumberAndStatus("AGT-1", "ACTIVE")).thenReturn(Optional.of(assignedAgent));

        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("USR-1")).thenReturn(Optional.of(user));
        var customer = new Customer(userId, "CUS-1", "Test", null, "Customer", "ZWE", "ZWE");
        setId(customer, customerId);
        when(customers.findByUserId(userId)).thenReturn(Optional.of(customer));
        var wallet = new Wallet("WLT-1", customerId, "USD");
        setId(wallet, walletId);
        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(Optional.of(wallet));
        when(balances.findByWalletIdForUpdate(walletId)).thenReturn(Optional.of(mock(zw.epay.core.domain.WalletBalance.class)));

        var existing = new WithdrawalRequest("WDR-EXISTING", customerId, walletId,
                new BigDecimal("25.00"), "USD", "idem-1", OffsetDateTime.now().plusMinutes(20), null);
        when(withdrawals.findByCustomerIdAndIdempotencyKey(customerId, "idem-1")).thenReturn(Optional.of(existing));

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        var response = service.create("USR-1", "idem-1",
                new WithdrawalCreateRequest(new BigDecimal("25.00"), "USD", "1234", "AGT-1"));

        assertEquals("WDR-EXISTING", response.withdrawalReference());
        assertEquals("PENDING_AGENT", response.status());
        verify(pins).verify(userId, "1234");
        verify(withdrawals).lockIdempotencyKey(customerId + ":idem-1");
        verify(ledger, never()).postBalanced(anyString(), anyString(), anyString(), anyString(), anyList(), anyString());
        verify(withdrawals, never()).save(any(WithdrawalRequest.class));
    }

    @Test
    void rejectsReusedIdempotencyKeyWithDifferentAmount() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);
        var assignedAgent = mock(zw.epay.core.domain.CashoutAgent.class);
        when(agents.findByAgentNumberAndStatus("AGT-1", "ACTIVE")).thenReturn(Optional.of(assignedAgent));

        UUID userId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("USR-1")).thenReturn(Optional.of(user));
        var customer = new Customer(userId, "CUS-1", "Test", null, "Customer", "ZWE", "ZWE");
        setId(customer, customerId);
        when(customers.findByUserId(userId)).thenReturn(Optional.of(customer));
        var wallet = new Wallet("WLT-1", customerId, "USD");
        setId(wallet, walletId);
        when(wallets.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(Optional.of(wallet));
        when(balances.findByWalletIdForUpdate(walletId)).thenReturn(Optional.of(mock(zw.epay.core.domain.WalletBalance.class)));
        when(withdrawals.findByCustomerIdAndIdempotencyKey(customerId, "idem-2")).thenReturn(Optional.of(
                new WithdrawalRequest("WDR-EXISTING", customerId, walletId, new BigDecimal("25.00"), "USD",
                        "idem-2", OffsetDateTime.now().plusMinutes(20), null))));

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        assertThrows(IllegalArgumentException.class, () -> service.create("USR-1", "idem-2",
                new WithdrawalCreateRequest(new BigDecimal("30.00"), "USD", "1234", "AGT-1")));
        verify(ledger, never()).postBalanced(anyString(), anyString(), anyString(), anyString(), anyList(), anyString());
    }

    @Test
    void completedWithdrawalCannotBeRedeemedTwice() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);

        UUID userId = UUID.randomUUID();
        UUID agentId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("AGT-1")).thenReturn(Optional.of(user));
        var agent = mock(zw.epay.core.domain.CashoutAgent.class);
        when(agent.getId()).thenReturn(agentId);
        when(agent.getUserId()).thenReturn(userId);
        when(agents.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(Optional.of(agent));

        var withdrawal = new WithdrawalRequest("WDR-1", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("25.00"), "USD", "idem", OffsetDateTime.now().plusMinutes(20), agentId);
        withdrawal.complete(agentId);
        when(withdrawals.findByReferenceForUpdate("WDR-1")).thenReturn(Optional.of(withdrawal));

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        assertThrows(IllegalStateException.class, () -> service.redeemForAgent("AGT-1",
                new zw.epay.core.api.WithdrawalRedeemRequest("WDR-1", "1234")));
        verify(pins).verify(userId, "1234");
        verify(ledger, never()).postBalanced(anyString(), anyString(), anyString(), anyString(), anyList(), anyString());
    }

    @Test
    void customerCannotAccessAgentQueueWithoutProvisionedAgentRecord() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);
        UUID userId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("CUS-1")).thenReturn(Optional.of(user));
        when(agents.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(Optional.empty());

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        assertThrows(IllegalArgumentException.class, () -> service.agentQueue("CUS-1"));
        verify(withdrawals, never()).findTop100ByAssignedAgentIdAndStatusAndExpiresAtAfterOrderByCreatedAtAsc(any(), anyString(), any());
    }


    @Test
    void activeAgentRedemptionPostsBalancedSandboxSettlementExactlyOnce() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);
        UUID agentUserId = UUID.randomUUID();
        UUID agentId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(agentUserId);
        when(users.findByUserNumber("AGT-2")).thenReturn(Optional.of(user));
        var agent = mock(zw.epay.core.domain.CashoutAgent.class);
        when(agent.getId()).thenReturn(agentId);
        when(agent.getUserId()).thenReturn(agentUserId);
        when(agents.findByUserIdAndStatus(agentUserId, "ACTIVE")).thenReturn(Optional.of(agent));

        var withdrawal = new WithdrawalRequest("WDR-REDEEM", UUID.randomUUID(), UUID.randomUUID(),
                new BigDecimal("25.00"), "USD", "idem-redeem", OffsetDateTime.now().plusMinutes(10), agentId);
        when(withdrawals.findByReferenceForUpdate("WDR-REDEEM")).thenReturn(Optional.of(withdrawal));
        var escrow = new LedgerAccount("EPAY-CASHOUT-ESCROW-USD", "Cashout escrow", "LIABILITY", "SYSTEM", null, "USD");
        var disbursed = new LedgerAccount("EPAY-CASHOUT-DISBURSED-USD", "Sandbox disbursement", "EXPENSE", "SYSTEM", null, "USD");
        setId(escrow, UUID.randomUUID());
        setId(disbursed, UUID.randomUUID());
        when(accounts.findByAccountNumber("EPAY-CASHOUT-ESCROW-USD")).thenReturn(Optional.of(escrow));
        when(accounts.findByAccountNumber("EPAY-CASHOUT-DISBURSED-USD")).thenReturn(Optional.of(disbursed));

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        var response = service.redeemForAgent("AGT-2",
                new zw.epay.core.api.WithdrawalRedeemRequest("WDR-REDEEM", "1234"));

        assertEquals("COMPLETED", response.status());
        assertEquals(agentId, withdrawal.getCompletedByAgentId());
        verify(pins).verify(agentUserId, "1234");
        verify(ledger).postBalanced(eq("CASHOUT_SANDBOX_REDEEM"), eq("WDR-REDEEM"),
                contains("external cash payout is not initiated"), eq("WITHDRAWAL"),
                argThat(lines -> lines.size() == 2
                        && lines.get(0).accountId().equals(escrow.getId())
                        && lines.get(0).direction().equals("DEBIT")
                        && lines.get(1).accountId().equals(disbursed.getId())
                        && lines.get(1).direction().equals("CREDIT")), eq("USD"));
    }

    @Test
    void expiredAgentRedemptionRefundsCustomerAndDoesNotRecordPayout() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);
        UUID agentUserId = UUID.randomUUID();
        UUID agentId = UUID.randomUUID();
        UUID customerId = UUID.randomUUID();
        UUID walletId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(agentUserId);
        when(users.findByUserNumber("AGT-3")).thenReturn(Optional.of(user));
        var agent = mock(zw.epay.core.domain.CashoutAgent.class);
        when(agent.getId()).thenReturn(agentId);
        when(agent.getUserId()).thenReturn(agentUserId);
        when(agents.findByUserIdAndStatus(agentUserId, "ACTIVE")).thenReturn(Optional.of(agent));
        var withdrawal = new WithdrawalRequest("WDR-EXPIRED", customerId, walletId,
                new BigDecimal("10.00"), "USD", "idem-expired", OffsetDateTime.now().minusMinutes(1), agentId);
        when(withdrawals.findByReferenceForUpdate("WDR-EXPIRED")).thenReturn(Optional.of(withdrawal));
        var balance = mock(zw.epay.core.domain.WalletBalance.class);
        when(balances.findByWalletIdForUpdate(walletId)).thenReturn(Optional.of(balance));
        var customerAccount = new LedgerAccount("CUSTOMER-USD", "Customer", "LIABILITY", "CUSTOMER", customerId, "USD");
        var escrow = new LedgerAccount("EPAY-CASHOUT-ESCROW-USD", "Cashout escrow", "LIABILITY", "SYSTEM", null, "USD");
        setId(customerAccount, UUID.randomUUID());
        setId(escrow, UUID.randomUUID());
        when(accounts.findByOwnerIdAndCurrencyCode(customerId, "USD")).thenReturn(Optional.of(customerAccount));
        when(accounts.findByAccountNumber("EPAY-CASHOUT-ESCROW-USD")).thenReturn(Optional.of(escrow));

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        var response = service.redeemForAgent("AGT-3",
                new zw.epay.core.api.WithdrawalRedeemRequest("WDR-EXPIRED", "1234"));

        assertEquals("EXPIRED", response.status());
        verify(ledger).postBalanced(eq("CASHOUT_EXPIRE"), eq("WDR-EXPIRED"),
                anyString(), eq("WITHDRAWAL"), anyList(), eq("USD"));
        verify(balance).credit(new BigDecimal("10.00"));
        verify(ledger, never()).postBalanced(eq("CASHOUT_SANDBOX_REDEEM"), anyString(),
                anyString(), anyString(), anyList(), anyString());
    }

    @Test
    void invalidAgentPinRejectsRedemptionBeforeLoadingWithdrawalOrPostingLedger() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);
        UUID agentUserId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(agentUserId);
        when(users.findByUserNumber("AGT-BAD-PIN")).thenReturn(Optional.of(user));
        var agent = mock(zw.epay.core.domain.CashoutAgent.class);
        when(agent.getUserId()).thenReturn(agentUserId);
        when(agents.findByUserIdAndStatus(agentUserId, "ACTIVE")).thenReturn(Optional.of(agent));
        doThrow(new IllegalArgumentException("INVALID_TRANSACTION_PIN"))
                .when(pins).verify(agentUserId, "0000");

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        assertThrows(IllegalArgumentException.class, () -> service.redeemForAgent("AGT-BAD-PIN",
                new zw.epay.core.api.WithdrawalRedeemRequest("WDR-SECURE", "0000")));

        verify(pins).verify(agentUserId, "0000");
        verify(withdrawals, never()).findByReferenceForUpdate(anyString());
        verifyNoInteractions(ledger);
    }

    @Test
    void inactiveAgentCannotRedeemEvenWithValidReferenceAndPin() {
        var users = mock(UserRepository.class);
        var customers = mock(CustomerRepository.class);
        var wallets = mock(WalletLookupRepository.class);
        var balances = mock(WalletBalanceRepository.class);
        var accounts = mock(LedgerAccountRepository.class);
        var withdrawals = mock(WithdrawalRequestRepository.class);
        var ledger = mock(LedgerPostingService.class);
        var pins = mock(TransactionPinService.class);
        var agents = mock(CashoutAgentRepository.class);
        UUID userId = UUID.randomUUID();
        var user = mock(zw.epay.core.domain.IdentityUser.class);
        when(user.getId()).thenReturn(userId);
        when(users.findByUserNumber("AGT-INACTIVE")).thenReturn(Optional.of(user));
        when(agents.findByUserIdAndStatus(userId, "ACTIVE")).thenReturn(Optional.empty());

        var service = new WithdrawalService(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents);
        assertThrows(IllegalArgumentException.class, () -> service.redeemForAgent("AGT-INACTIVE",
                new zw.epay.core.api.WithdrawalRedeemRequest("WDR-SECURE", "1234")));

        verifyNoInteractions(pins, withdrawals, ledger);
    }

    private static void setId(Object entity, UUID id) {
        try {
            var field = entity.getClass().getDeclaredField("id");
            field.setAccessible(true);
            field.set(entity, id);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }
}
