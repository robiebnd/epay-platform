package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.PaymentLinkCreateRequest;
import zw.epay.core.api.PaymentLinkResponse;
import zw.epay.core.domain.PaymentLink;
import zw.epay.core.money.MoneyRules;
import zw.epay.core.repository.MerchantRepository;
import zw.epay.core.repository.PaymentLinkRepository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** Shareable payment requests. Only the merchant's owner can create them, so links cannot be forged in a merchant's name. */
@Service
public class PaymentLinkService {
    private final PaymentLinkRepository links;
    private final MerchantRepository merchants;

    public PaymentLinkService(PaymentLinkRepository links, MerchantRepository merchants) {
        this.links = links;
        this.merchants = merchants;
    }

    @Transactional
    public PaymentLinkResponse create(PaymentLinkCreateRequest r, UUID callerCustomerId) {
        if (r == null) throw new IllegalArgumentException("REQUEST_REQUIRED");
        var m = merchants.findByMerchantNumber(r.merchantNumber())
                .filter(x -> callerCustomerId != null && callerCustomerId.equals(x.getCustomerId()))
                .orElseThrow(() -> new IllegalArgumentException("MERCHANT_NOT_FOUND"));
        if (!"ACTIVE".equals(m.getStatus())) throw new IllegalStateException("MERCHANT_NOT_ACTIVE");
        if (!"USD".equals(r.currencyCode())) throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        MoneyRules.requirePositive(r.amount(), r.currencyCode());
        OffsetDateTime now = OffsetDateTime.now(ZoneOffset.UTC);
        OffsetDateTime expires = r.expiresAt() == null ? now.plusDays(30) : r.expiresAt();
        if (!expires.isAfter(now) || expires.isAfter(now.plusDays(90)))
            throw new IllegalArgumentException("PAYMENT_LINK_EXPIRY_MUST_BE_WITHIN_90_DAYS");
        var l = links.save(new PaymentLink("LNK-" + UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase(),
                m.getId(), r.amount(), r.currencyCode(), r.description(), expires));
        return map(l);
    }

    @Transactional(readOnly = true)
    public PaymentLinkResponse get(String ref) {
        return map(links.findByLinkReference(ref).orElseThrow(() -> new IllegalArgumentException("PAYMENT_LINK_NOT_FOUND")));
    }

    private static PaymentLinkResponse map(PaymentLink l) {
        return new PaymentLinkResponse(l.getLinkReference(), l.getAmount(), l.getCurrencyCode(), l.getDescription(),
                l.getStatus(), l.getExpiresAt());
    }
}
