package zw.epay.core.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import zw.epay.core.api.QrCreateRequest;
import zw.epay.core.api.QrResponse;
import zw.epay.core.domain.QrCode;
import zw.epay.core.money.MoneyRules;
import zw.epay.core.qr.EmvQrEncoder;
import zw.epay.core.repository.MerchantRepository;
import zw.epay.core.repository.QrCodeRepository;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

/** Merchant QR codes in EMVCo merchant-presented format. Only the merchant's owner can create them. */
@Service
public class QrService {
    private final QrCodeRepository qrs;
    private final MerchantRepository merchants;

    public QrService(QrCodeRepository qrs, MerchantRepository merchants) {
        this.qrs = qrs;
        this.merchants = merchants;
    }

    @Transactional
    public QrResponse create(QrCreateRequest r, UUID callerCustomerId) {
        if (r == null) throw new IllegalArgumentException("REQUEST_REQUIRED");
        var m = merchants.findByMerchantNumber(r.merchantNumber())
                .filter(x -> callerCustomerId != null && callerCustomerId.equals(x.getCustomerId()))
                .orElseThrow(() -> new IllegalArgumentException("MERCHANT_NOT_FOUND"));
        if (!"ACTIVE".equals(m.getStatus())) throw new IllegalStateException("MERCHANT_NOT_ACTIVE");
        if (!"USD".equals(r.currencyCode()) && !"ZWG".equals(r.currencyCode()))
            throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        if (!"STATIC".equals(r.mode()) && !"DYNAMIC".equals(r.mode()))
            throw new IllegalArgumentException("INVALID_QR_MODE");
        boolean dynamic = "DYNAMIC".equals(r.mode());
        if (dynamic && r.fixedAmount() == null) throw new IllegalArgumentException("DYNAMIC_QR_REQUIRES_AMOUNT");
        if (r.fixedAmount() != null) MoneyRules.requirePositive(r.fixedAmount(), r.currencyCode());

        String ref = "QR-" + UUID.randomUUID().toString().replace("-", "").substring(0, 18).toUpperCase();
        String payload = EmvQrEncoder.encode(new EmvQrEncoder.MerchantQr(dynamic, m.getMerchantNumber(), m.getMcc(),
                r.currencyCode(), r.fixedAmount(), m.getDisplayName(), null, ref));
        // Dynamic QR codes are single-purpose and expire; static codes stay valid until disabled.
        OffsetDateTime expires = dynamic ? OffsetDateTime.now(ZoneOffset.UTC).plusMinutes(30) : null;
        var q = qrs.save(new QrCode(m.getId(), ref, payload, r.mode(), r.currencyCode(), r.fixedAmount(), expires));
        return map(q);
    }

    @Transactional(readOnly = true)
    public QrResponse get(String ref) {
        return map(qrs.findByQrReference(ref).orElseThrow(() -> new IllegalArgumentException("QR_NOT_FOUND")));
    }

    private static QrResponse map(QrCode q) {
        return new QrResponse(q.getId(), q.getQrReference(), q.getPayload(), q.getMode(), q.getCurrencyCode(),
                q.getFixedAmount(), q.getStatus(), q.getExpiresAt());
    }
}
