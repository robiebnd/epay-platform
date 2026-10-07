package zw.epay.core.service;
import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import zw.epay.core.domain.PaymentEvent; import zw.epay.core.repository.PaymentEventRepository; import java.util.UUID;
@Service public class WebhookDeliveryService {
 private final PaymentEventRepository events; private final WebhookSignatureService signatures;
 public WebhookDeliveryService(PaymentEventRepository events,WebhookSignatureService signatures){this.events=events;this.signatures=signatures;}
 @Transactional public DeliveryResult prepare(UUID checkoutId,String endpoint,String secret){
  var list=events.findByCheckoutSessionIdOrderByCreatedAtAsc(checkoutId);if(list.isEmpty())throw new IllegalArgumentException("PAYMENT_EVENT_NOT_FOUND");PaymentEvent e=list.get(list.size()-1);
  String signature=signatures.sign(e.getPayload(),secret);
  return new DeliveryResult(e.getEventReference(),e.getEventType(),endpoint,e.getPayload(),signature,"PENDING");
 }
 public record DeliveryResult(String eventReference,String eventType,String endpoint,String payload,String signature,String status){}
}