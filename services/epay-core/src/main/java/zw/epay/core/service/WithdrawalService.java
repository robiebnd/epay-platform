package zw.epay.core.service;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.AgentWithdrawalResponse;
import zw.epay.core.api.WithdrawalRedeemRequest;
import zw.epay.core.api.WithdrawalCreateRequest;
import zw.epay.core.api.WithdrawalResponse;
import zw.epay.core.domain.Customer;
import zw.epay.core.domain.WithdrawalRequest;
import zw.epay.core.repository.*;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;

@Service
public class WithdrawalService {
    private static final String CURRENCY = "USD";
    private static final String ESCROW_ACCOUNT = "EPAY-CASHOUT-ESCROW-USD";
    private static final String DISBURSED_ACCOUNT = "EPAY-CASHOUT-DISBURSED-USD";
    private static final BigDecimal MIN_AMOUNT = new BigDecimal("1.00");
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("1000.00");
    private static final int TTL_MINUTES = 30;

    private final UserRepository users;
    private final CustomerRepository customers;
    private final WalletLookupRepository wallets;
    private final WalletBalanceRepository balances;
    private final LedgerAccountRepository accounts;
    private final WithdrawalRequestRepository withdrawals;
    private final LedgerPostingService ledger;
    private final TransactionPinService pins;
    private final CashoutAgentRepository agents;
    private final CustomerNotificationService notifications;

    public WithdrawalService(UserRepository users, CustomerRepository customers,
            WalletLookupRepository wallets, WalletBalanceRepository balances,
            LedgerAccountRepository accounts, WithdrawalRequestRepository withdrawals,
            LedgerPostingService ledger, TransactionPinService pins, CashoutAgentRepository agents) {
        this(users, customers, wallets, balances, accounts, withdrawals, ledger, pins, agents, null);
    }

    @Autowired
    public WithdrawalService(UserRepository users, CustomerRepository customers,
            WalletLookupRepository wallets, WalletBalanceRepository balances,
            LedgerAccountRepository accounts, WithdrawalRequestRepository withdrawals,
            LedgerPostingService ledger, TransactionPinService pins, CashoutAgentRepository agents,
            CustomerNotificationService notifications) {
        this.users = users; this.customers = customers; this.wallets = wallets;
        this.balances = balances; this.accounts = accounts; this.withdrawals = withdrawals;
        this.ledger = ledger; this.pins = pins; this.agents = agents; this.notifications = notifications;
    }

    @Transactional(noRollbackFor = TransactionPinRejectedException.class)
    public WithdrawalResponse create(String userNumber, String idempotencyKey, WithdrawalCreateRequest request) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100)
            throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
        if (request == null || request.amount() == null || request.amount().scale() > 2
                || request.amount().compareTo(MIN_AMOUNT) < 0 || request.amount().compareTo(MAX_AMOUNT) > 0)
            throw new IllegalArgumentException("WITHDRAWAL_AMOUNT_MUST_BE_BETWEEN_1_AND_1000_USD");
        if (!CURRENCY.equals(request.currencyCode())) throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");

        Customer customer = customerForUser(userNumber);
        String agentCode = request.agentCode() == null ? "" : request.agentCode().trim().toUpperCase();
        if (agentCode.isBlank()) throw new IllegalArgumentException("AGENT_CODE_REQUIRED");
        var assignedAgent = agents.findByAgentNumberAndStatus(agentCode, "ACTIVE")
                .orElseThrow(() -> new IllegalArgumentException("ACTIVE_AGENT_CODE_NOT_FOUND"));
        pins.verify(customer.getUserId(), request.transactionPin());
        withdrawals.lockIdempotencyKey(customer.getId() + ":" + idempotencyKey);
        var wallet = wallets.findByOwnerIdAndCurrencyCode(customer.getId(), CURRENCY)
                .orElseThrow(() -> new IllegalArgumentException("WALLET_NOT_FOUND"));
        var balance = balances.findByWalletIdForUpdate(wallet.getId())
                .orElseThrow(() -> new IllegalArgumentException("BALANCE_NOT_FOUND"));

        var existing = withdrawals.findByCustomerIdAndIdempotencyKey(customer.getId(), idempotencyKey);
        if (existing.isPresent()) {
            WithdrawalRequest prior = existing.get();
            if (prior.getAmount().compareTo(request.amount()) != 0 || !prior.getCurrencyCode().equals(request.currencyCode()))
                throw new IllegalArgumentException("IDEMPOTENCY_KEY_REUSED");
            return response(prior);
        }

        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        String reference = "WDR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 20).toUpperCase();
        var customerAccount = accounts.findByOwnerIdAndCurrencyCode(customer.getId(), CURRENCY)
                .orElseThrow(() -> new IllegalArgumentException("LEDGER_ACCOUNT_NOT_FOUND"));
        var escrow = accounts.findByAccountNumber(ESCROW_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("CASHOUT_ESCROW_ACCOUNT_NOT_CONFIGURED"));

        balance.debit(request.amount());
        ledger.postBalanced("CASHOUT_REQUEST", reference, "Reserve funds for customer cash withdrawal", "WITHDRAWAL",
                List.of(new LedgerPostingService.PostingLine(customerAccount.getId(), "DEBIT", request.amount()),
                        new LedgerPostingService.PostingLine(escrow.getId(), "CREDIT", request.amount())), CURRENCY);
        WithdrawalRequest withdrawal = withdrawals.save(new WithdrawalRequest(reference, customer.getId(),
                wallet.getId(), request.amount(), CURRENCY, idempotencyKey, now.plusMinutes(TTL_MINUTES), assignedAgent.getId()));
        notify(customer.getUserId(), "Cash-out requested", "Your " + request.amount() + " USD cash-out request is ready for an authorised agent. It expires in 30 minutes.", "WITHDRAWAL", withdrawal);
        return response(withdrawal);
    }

    @Transactional(readOnly = true)
    public List<WithdrawalResponse> history(String userNumber) {
        Customer customer = customerForUser(userNumber);
        return withdrawals.findByCustomerIdOrderByCreatedAtDesc(customer.getId()).stream().map(this::response).toList();
    }

    @Transactional
    public WithdrawalResponse cancel(String userNumber, String reference) {
        Customer customer = customerForUser(userNumber);
        WithdrawalRequest withdrawal = withdrawals.findByReferenceAndCustomerForUpdate(reference, customer.getId())
                .orElseThrow(() -> new IllegalArgumentException("WITHDRAWAL_NOT_FOUND"));
        if (!"PENDING_AGENT".equals(withdrawal.getStatus())) throw new IllegalStateException("WITHDRAWAL_NOT_PENDING");
        if (!withdrawal.getExpiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
            refund(withdrawal, "CASHOUT_EXPIRE");
            withdrawal.expire();
            notify(customer.getUserId(), "Cash-out expired", "Your cash-out request expired and the reserved funds were returned to your wallet.", "WITHDRAWAL", withdrawal);
            return response(withdrawal);
        }
        refund(withdrawal, "CASHOUT_CANCEL");
        withdrawal.cancel();
        notify(customer.getUserId(), "Cash-out cancelled", "Your cash-out request was cancelled and the reserved funds were returned to your wallet.", "WITHDRAWAL", withdrawal);
        return response(withdrawal);
    }

    @Transactional(readOnly = true)
    public List<AgentWithdrawalResponse> agentQueue(String userNumber) {
        var agent = activeAgent(userNumber);
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        return withdrawals.findTop100ByAssignedAgentIdAndStatusAndExpiresAtAfterOrderByCreatedAtAsc(agent.getId(), "PENDING_AGENT", now)
                .stream().map(w -> new AgentWithdrawalResponse(w.getWithdrawalReference(), w.getAmount(),
                        w.getCurrencyCode(), w.getStatus(), w.getCreatedAt(), w.getExpiresAt())).toList();
    }

    @Transactional(noRollbackFor = TransactionPinRejectedException.class)
    public WithdrawalResponse redeemForAgent(String userNumber, WithdrawalRedeemRequest request) {
        if (request == null || request.withdrawalReference() == null || request.withdrawalReference().isBlank())
            throw new IllegalArgumentException("WITHDRAWAL_REFERENCE_REQUIRED");
        var agent = activeAgent(userNumber);
        pins.verify(agent.getUserId(), request.transactionPin());
        WithdrawalRequest withdrawal = withdrawals.findByReferenceForUpdate(request.withdrawalReference())
                .orElseThrow(() -> new IllegalArgumentException("WITHDRAWAL_NOT_FOUND"));
        if (!"PENDING_AGENT".equals(withdrawal.getStatus()))
            throw new IllegalStateException("WITHDRAWAL_NOT_PENDING");
        if (withdrawal.getAssignedAgentId() == null || !withdrawal.getAssignedAgentId().equals(agent.getId()))
            throw new IllegalArgumentException("WITHDRAWAL_ASSIGNED_TO_DIFFERENT_AGENT");
        if (!withdrawal.getExpiresAt().isAfter(OffsetDateTime.now(ZoneOffset.UTC))) {
            refund(withdrawal, "CASHOUT_EXPIRE");
            withdrawal.expire();
            var expiredCustomer = customers.findById(withdrawal.getCustomerId()).orElse(null);
            if (expiredCustomer != null) notify(expiredCustomer.getUserId(), "Cash-out expired", "Your cash-out request expired and the reserved funds were returned to your wallet.", "WITHDRAWAL", withdrawal);
            return response(withdrawal);
        }

        var escrow = accounts.findByAccountNumber(ESCROW_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("CASHOUT_ESCROW_ACCOUNT_NOT_CONFIGURED"));
        var disbursed = accounts.findByAccountNumber(DISBURSED_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("CASHOUT_DISBURSEMENT_ACCOUNT_NOT_CONFIGURED"));
        ledger.postBalanced("CASHOUT_SANDBOX_REDEEM", withdrawal.getWithdrawalReference(),
                "Sandbox agent confirms cash-out redemption; external cash payout is not initiated",
                "WITHDRAWAL", List.of(
                        new LedgerPostingService.PostingLine(escrow.getId(), "DEBIT", withdrawal.getAmount()),
                        new LedgerPostingService.PostingLine(disbursed.getId(), "CREDIT", withdrawal.getAmount())),
                withdrawal.getCurrencyCode());
        withdrawal.complete(agent.getId());
        var customer = customers.findById(withdrawal.getCustomerId()).orElse(null);
        if (customer != null) notify(customer.getUserId(), "Cash-out redeemed", "Your cash-out request was marked completed in the sandbox. No physical cash payout was made by e-Pay.", "WITHDRAWAL", withdrawal);
        return response(withdrawal);
    }

    private zw.epay.core.domain.CashoutAgent activeAgent(String userNumber) {
        var user = users.findByUserNumber(userNumber).orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        return agents.findByUserIdAndStatus(user.getId(), "ACTIVE")
                .orElseThrow(() -> new IllegalArgumentException("ACTIVE_CASHOUT_AGENT_REQUIRED"));
    }

    @Scheduled(fixedDelayString = "${epay.withdrawals.expiry-sweep-ms:60000}")
    @Transactional
    public void refundExpired() {
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        for (WithdrawalRequest candidate : withdrawals.findTop100ByStatusAndExpiresAtBeforeOrderByExpiresAtAsc("PENDING_AGENT", now)) {
            WithdrawalRequest current = withdrawals.findByReferenceForUpdate(candidate.getWithdrawalReference()).orElse(null);
            if (current == null || !"PENDING_AGENT".equals(current.getStatus()) || current.getExpiresAt().isAfter(now)) continue;
            refund(current, "CASHOUT_EXPIRE");
            current.expire();
            var customer = customers.findById(current.getCustomerId()).orElse(null);
            if (customer != null) notify(customer.getUserId(), "Cash-out expired", "Your cash-out request expired and the reserved funds were returned to your wallet.", "WITHDRAWAL", current);
        }
    }

    private void notify(UUID userId, String title, String message, String category, WithdrawalRequest withdrawal) {
        if (notifications != null) notifications.createForUser(userId, title, message, category, "WITHDRAWAL", withdrawal.getId());
    }

    private void refund(WithdrawalRequest withdrawal, String operation) {
        var balance = balances.findByWalletIdForUpdate(withdrawal.getWalletId())
                .orElseThrow(() -> new IllegalArgumentException("BALANCE_NOT_FOUND"));
        var customerAccount = accounts.findByOwnerIdAndCurrencyCode(withdrawal.getCustomerId(), withdrawal.getCurrencyCode())
                .orElseThrow(() -> new IllegalArgumentException("LEDGER_ACCOUNT_NOT_FOUND"));
        var escrow = accounts.findByAccountNumber(ESCROW_ACCOUNT)
                .orElseThrow(() -> new IllegalStateException("CASHOUT_ESCROW_ACCOUNT_NOT_CONFIGURED"));
        ledger.postBalanced(operation, withdrawal.getWithdrawalReference(), "Release reserved cash-out funds to customer", "WITHDRAWAL",
                List.of(new LedgerPostingService.PostingLine(escrow.getId(), "DEBIT", withdrawal.getAmount()),
                        new LedgerPostingService.PostingLine(customerAccount.getId(), "CREDIT", withdrawal.getAmount())),
                withdrawal.getCurrencyCode());
        balance.credit(withdrawal.getAmount());
    }

    private Customer customerForUser(String userNumber) {
        var user = users.findByUserNumber(userNumber).orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        return customers.findByUserId(user.getId()).orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
    }

    private WithdrawalResponse response(WithdrawalRequest w) {
        return new WithdrawalResponse(w.getWithdrawalReference(), w.getAmount(), w.getCurrencyCode(),
                w.getStatus(), w.getQrPayload(), w.getCreatedAt(), w.getExpiresAt(), w.getCompletedAt());
    }
}
