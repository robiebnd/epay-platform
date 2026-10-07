package zw.epay.core.api;
import java.math.BigDecimal;
import java.util.UUID;
public interface PaymentRail {
 RailResponse authorize(RailRequest request);
 RailResponse capture(UUID authorizationId);
 RailResponse query(UUID externalId);
 RailResponse refund(UUID externalId,BigDecimal amount);
 record RailRequest(UUID paymentId,BigDecimal amount,String currency,String reference){}
 record RailResponse(UUID externalId,String status,String message){}
}