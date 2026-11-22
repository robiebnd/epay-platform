package zw.epay.core.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.transfer.OutboundTransfer;
import zw.epay.core.transfer.OutboundTransferService;
import zw.epay.core.transfer.OutboundTransferStore;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;

/** Wallet to bank account transfers over an external rail. */
@RestController
@RequestMapping("/api/v1/bank-transfers")
public class BankTransferController {

    private final OutboundTransferService service;
    private final CurrentCustomer currentCustomer;

    public BankTransferController(OutboundTransferService service, CurrentCustomer currentCustomer) {
        this.service = service;
        this.currentCustomer = currentCustomer;
    }

    public record CreateRequest(BigDecimal amount, String currencyCode, String bankCode, String accountNumber,
                                String accountName, String reference, String transactionPin) {}

    public record ConfirmRequest(UUID challengeId, String code) {}

    public record HistoryEntry(String fromStatus, String toStatus, String detail, OffsetDateTime at) {}

    public record TransferView(String transferReference, String status, BigDecimal amount, BigDecimal fee,
                               BigDecimal tax, BigDecimal total, String currencyCode, String bankCode,
                               String accountNumber, String accountName, String reference, String failureCode,
                               UUID challengeId, OffsetDateTime actionExpiresAt, OffsetDateTime createdAt,
                               OffsetDateTime completedAt, List<HistoryEntry> history) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public TransferView create(@RequestBody CreateRequest r, @RequestHeader("Idempotency-Key") String key,
                               Authentication auth) {
        var request = r == null ? null : new OutboundTransferStore.NewTransfer(r.amount(), r.currencyCode(),
                r.bankCode(), r.accountNumber(), r.accountName(), r.reference());
        return view(service.create(currentCustomer.id(auth), auth.getName(), request, key,
                r == null ? null : r.transactionPin()), false);
    }

    @PostMapping("/{reference}/confirm")
    public TransferView confirm(@PathVariable String reference, @RequestBody ConfirmRequest r, Authentication auth) {
        return view(service.confirm(currentCustomer.id(auth), auth.getName(), reference,
                r == null ? null : r.challengeId(), r == null ? null : r.code()), false);
    }

    @PostMapping("/{reference}/cancel")
    public TransferView cancel(@PathVariable String reference, Authentication auth) {
        return view(service.cancel(currentCustomer.id(auth), reference), false);
    }

    @GetMapping("/{reference}")
    public TransferView get(@PathVariable String reference, Authentication auth) {
        return view(service.get(currentCustomer.id(auth), reference), true);
    }

    @GetMapping
    public List<TransferView> list(Authentication auth) {
        return service.list(currentCustomer.id(auth)).stream().map(t -> view(t, false)).toList();
    }

    private TransferView view(OutboundTransfer t, boolean withHistory) {
        List<HistoryEntry> history = withHistory
                ? service.history(t.getId()).stream()
                    .map(e -> new HistoryEntry(e.getFromStatus(), e.getToStatus(), e.getDetail(), e.getCreatedAt())).toList()
                : null;
        boolean awaiting = t.getStatus() == zw.epay.core.transfer.TransferStatus.REQUIRES_ACTION;
        String account = t.getAccountNumber();
        String masked = account.length() <= 4 ? "****" : "****" + account.substring(account.length() - 4);
        return new TransferView(t.getTransferReference(), t.getStatus().name(), t.getAmount(), t.getFeeAmount(),
                t.getTaxAmount(), t.getTotalAmount(), t.getCurrencyCode(), t.getBankCode(), masked, t.getAccountName(),
                t.getReference(), t.getFailureCode(), awaiting ? t.getOtpChallengeId() : null,
                awaiting ? t.getExpiresAt() : null, t.getCreatedAt(), t.getCompletedAt(), history);
    }
}
