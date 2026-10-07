package zw.epay.core.service;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import zw.epay.core.api.*; import zw.epay.core.domain.PaymentLink; import zw.epay.core.repository.*; import java.time.OffsetDateTime; import java.util.UUID;
@Service public class PaymentLinkService {
 private final PaymentLinkRepository links; private final MerchantRepository merchants;
 public PaymentLinkService(PaymentLinkRepository links,MerchantRepository merchants){this.links=links;this.merchants=merchants;}
 @Transactional public PaymentLinkResponse create(PaymentLinkCreateRequest r){var m=merchants.findByMerchantNumber(r.merchantNumber()).orElseThrow(()->new IllegalArgumentException("MERCHANT_NOT_FOUND"));if(r.amount()==null||r.amount().signum()<=0)throw new IllegalArgumentException("INVALID_AMOUNT");if(!"USD".equals(r.currencyCode()))throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");var l=links.save(new PaymentLink("LNK-"+UUID.randomUUID().toString().replace("-","").substring(0,18).toUpperCase(),m.getId(),r.amount(),r.currencyCode(),r.description(),r.expiresAt()));return map(l);}
 @Transactional(readOnly=true) public PaymentLinkResponse get(String ref){return map(links.findByLinkReference(ref).orElseThrow(()->new IllegalArgumentException("PAYMENT_LINK_NOT_FOUND")));}
 private PaymentLinkResponse map(PaymentLink l){return new PaymentLinkResponse(l.getLinkReference(),l.getAmount(),l.getCurrencyCode(),l.getDescription(),l.getStatus(),l.getExpiresAt());}
}