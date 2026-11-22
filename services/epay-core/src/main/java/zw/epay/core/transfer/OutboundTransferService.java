package zw.epay.core.transfer;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import zw.epay.core.money.MoneyRules;
import zw.epay.core.rails.OutboundRail;
import zw.epay.core.rails.RailRegistry;
import zw.epay.core.repository.UserRepository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Wallet to bank transfers. Orchestrates the store's transactions around the external rail call:
 *
 * <ol>
 *   <li>{@code open}: one transaction holds the funds and moves to PROCESSING (or REQUIRES_ACTION).</li>
 *   <li>{@code leaseForSubmit} commits a lease, then the rail is called with no transaction open.</li>
 *   <li>{@code apply} records the answer: SUCCEEDED captures the hold and posts the journal; FAILED
 *       releases it; PENDING or UNKNOWN keep the hold and schedule a query.</li>
 * </ol>
 *
 * A crash at any point leaves a state the background resolver finishes: an unsent lease expires and
 * is queried (the rail is idempotent on our reference), and UNKNOWN is queried with backoff until
 * the rail answers. Funds are never released for an UNKNOWN transfer.
 */
@Service
public class OutboundTransferService {

    private static final Logger log = LoggerFactory.getLogger(OutboundTransferService.class);
    private static final Pattern BANK_CODE = Pattern.compile("^[A-Z0-9]{2,20}$");
    private static final Pattern ACCOUNT = Pattern.compile("^[0-9]{6,20}$");

    private final OutboundTransferStore store;
    private final OutboundTransferRepository transfers;
    private final RailRegistry rails;
    private final UserRepository users;

    public OutboundTransferService(OutboundTransferStore store, OutboundTransferRepository transfers,
                                   RailRegistry rails, UserRepository users) {
        this.store = store;
        this.transfers = transfers;
        this.rails = rails;
        this.users = users;
    }

    public OutboundTransfer create(UUID customerId, String userNumber, OutboundTransferStore.NewTransfer request,
                                   String idempotencyKey, String transactionPin) {
        if (idempotencyKey == null || idempotencyKey.isBlank() || idempotencyKey.length() > 100)
            throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
        OutboundTransferStore.NewTransfer r = validate(request);
        UUID userId = users.findByUserNumber(userNumber)
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND")).getId();
        OutboundRail rail = rails.bankTransfers();
        OutboundTransfer t = store.open(customerId, userId, userNumber, r, idempotencyKey, transactionPin, rail);
        if (t.getStatus() == TransferStatus.PROCESSING && t.getSubmitAttempts() == 0) {
            t = submit(t.getId());
        }
        return t;
    }

    public OutboundTransfer confirm(UUID customerId, String userNumber, String reference, UUID challengeId, String code) {
        OutboundTransfer t = store.confirm(customerId, userNumber, reference, challengeId, code);
        return t.getStatus() == TransferStatus.PROCESSING ? submit(t.getId()) : t;
    }

    public OutboundTransfer cancel(UUID customerId, String reference) {
        return store.cancel(customerId, reference);
    }

    public OutboundTransfer get(UUID customerId, String reference) {
        return store.get(customerId, reference);
    }

    public List<OutboundTransferEvent> history(UUID transferId) {
        return store.history(transferId);
    }

    public List<OutboundTransfer> list(UUID customerId) {
        return transfers.findByCustomerIdOrderByCreatedAtDesc(customerId, org.springframework.data.domain.PageRequest.of(0, 50));
    }

    /** Sends a leased transfer to its rail and applies the answer. */
    OutboundTransfer submit(UUID transferId) {
        OutboundRail.Instruction instruction = store.leaseForSubmit(transferId);
        if (instruction == null) return transfers.findById(transferId).orElseThrow();
        OutboundTransfer current = transfers.findById(transferId).orElseThrow();
        OutboundRail rail = rails.require(current.getRailCode());
        OutboundRail.Result result;
        try {
            result = rail.initiate(instruction);
        } catch (RuntimeException e) {
            // A timeout or broken connection does not tell us whether money moved.
            log.warn("Rail {} initiate for {} failed ambiguously: {}", rail.code(), instruction.reference(), e.toString());
            result = OutboundRail.Result.unknown(null);
        }
        return store.apply(transferId, result, false);
    }

    /** Resolves one PROCESSING or UNKNOWN transfer by querying its rail. */
    OutboundTransfer check(UUID transferId) {
        OutboundTransfer t = transfers.findById(transferId).orElse(null);
        if (t == null || (t.getStatus() != TransferStatus.PROCESSING && t.getStatus() != TransferStatus.UNKNOWN)) return t;
        if (t.getStatus() == TransferStatus.PROCESSING && t.getSubmitAttempts() == 0) {
            return submit(transferId); // opened but never sent (crash before the first send)
        }
        OutboundRail rail = rails.require(t.getRailCode());
        OutboundRail.Result result;
        try {
            result = rail.query(t.getTransferReference());
        } catch (RuntimeException e) {
            log.warn("Rail {} query for {} failed: {}", rail.code(), t.getTransferReference(), e.toString());
            result = OutboundRail.Result.unknown(null);
        }
        return store.apply(transferId, result, true);
    }

    @Scheduled(fixedDelayString = "${epay.transfers.resolve-ms:15000}")
    public void resolvePoll() {
        try {
            resolveDue(OffsetDateTime.now(ZoneOffset.UTC));
        } catch (RuntimeException e) {
            log.error("Transfer resolver failed", e);
        }
    }

    @Scheduled(fixedDelayString = "${epay.transfers.expire-ms:30000}")
    public void expirePoll() {
        try {
            for (UUID id : transfers.findExpiredAwaitingAction(OffsetDateTime.now(ZoneOffset.UTC), 200)) {
                store.expire(id);
            }
        } catch (RuntimeException e) {
            log.error("Transfer expiry sweep failed", e);
        }
    }

    public int resolveDue(OffsetDateTime now) {
        int checked = 0;
        for (UUID id : transfers.findDueForCheck(now, 50)) {
            try {
                check(id);
                checked++;
            } catch (RuntimeException e) {
                log.error("Resolving transfer {} failed", id, e);
            }
        }
        return checked;
    }

    static OutboundTransferStore.NewTransfer validate(OutboundTransferStore.NewTransfer r) {
        if (r == null) throw new IllegalArgumentException("REQUEST_REQUIRED");
        if (r.currencyCode() == null) throw new IllegalArgumentException("INVALID_CURRENCY");
        MoneyRules.requirePositive(r.amount(), r.currencyCode());
        String bank = r.bankCode() == null ? "" : r.bankCode().trim().toUpperCase();
        if (!BANK_CODE.matcher(bank).matches()) throw new IllegalArgumentException("INVALID_BANK_CODE");
        String account = r.accountNumber() == null ? "" : r.accountNumber().replaceAll("[\\s-]", "");
        if (!ACCOUNT.matcher(account).matches()) throw new IllegalArgumentException("INVALID_ACCOUNT_NUMBER");
        String name = r.accountName() == null ? "" : r.accountName().trim().replaceAll("\\s+", " ");
        if (name.length() < 2 || name.length() > 120) throw new IllegalArgumentException("INVALID_ACCOUNT_NAME");
        String reference = r.reference() == null ? null : r.reference().trim();
        if (reference != null && reference.length() > 120) throw new IllegalArgumentException("REFERENCE_TOO_LONG");
        return new OutboundTransferStore.NewTransfer(r.amount(), r.currencyCode(), bank, account, name, reference);
    }
}
