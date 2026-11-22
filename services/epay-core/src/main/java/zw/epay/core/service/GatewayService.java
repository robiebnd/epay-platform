package zw.epay.core.service;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import zw.epay.core.api.*; import zw.epay.core.domain.CheckoutSession; import zw.epay.core.repository.*; import java.math.BigDecimal; import java.time.OffsetDateTime; import java.util.UUID;
@Service public class GatewayService {
 private final CheckoutSessionRepository sessions; private final MerchantRepository merchants; private final FeeService fees;
 public GatewayService(CheckoutSessionRepository sessions,MerchantRepository merchants,FeeService fees){this.sessions=sessions;this.merchants=merchants;this.fees=fees;}
 /**
  * Creates a checkout for a merchant the caller owns. Webhooks go only to the merchant's registered,
  * verified endpoints, so a per-checkout webhook URL is not accepted (it allowed requests to arbitrary hosts).
  * Reusing an idempotency key with different parameters is rejected rather than silently ignored.
  */
 @Transactional public CheckoutResponse create(CheckoutCreateRequest r,String idem,UUID callerCustomerId){
  if(idem==null||idem.isBlank())throw new IllegalArgumentException("IDEMPOTENCY_KEY_REQUIRED");
  if(r==null)throw new IllegalArgumentException("REQUEST_REQUIRED");
  var m=merchants.findByMerchantNumber(r.merchantNumber()).filter(x->callerCustomerId!=null&&callerCustomerId.equals(x.getCustomerId())).orElseThrow(()->new IllegalArgumentException("MERCHANT_NOT_FOUND"));
  if(!"ACTIVE".equals(m.getStatus()))throw new IllegalStateException("MERCHANT_NOT_ACTIVE");
  var existing=sessions.findByMerchantIdAndIdempotencyKey(m.getId(),idem);
  if(existing.isPresent()){
   var e=existing.get();
   if(r.amount()==null||e.getAmount().compareTo(r.amount())!=0||!e.getCurrencyCode().equals(r.currencyCode()))throw new IllegalArgumentException("IDEMPOTENCY_KEY_REUSED");
   return map(e);
  }
  if(r.amount()==null||r.amount().signum()<=0)throw new IllegalArgumentException("INVALID_AMOUNT");
  var q=fees.quote(r.amount(),r.currencyCode(),"GATEWAY","EPAY_WALLET");
  var s=sessions.save(new CheckoutSession("CHK-"+UUID.randomUUID().toString().replace("-","").substring(0,18).toUpperCase(),m.getId(),q.amount(),q.currencyCode(),q.fee(),q.tax(),idem,r.successUrl(),r.cancelUrl(),null,OffsetDateTime.now().plusHours(2)));
  return map(s);
 }
 @Transactional(readOnly=true) public CheckoutResponse get(String ref){return map(sessions.findByCheckoutReference(ref).orElseThrow(()->new IllegalArgumentException("CHECKOUT_NOT_FOUND")));}
 private CheckoutResponse map(CheckoutSession s){return new CheckoutResponse(s.getCheckoutReference(),s.getAmount(),s.getFeeAmount(),s.getTaxAmount(),s.getTotalAmount(),s.getCurrencyCode(),s.getStatus());}
}