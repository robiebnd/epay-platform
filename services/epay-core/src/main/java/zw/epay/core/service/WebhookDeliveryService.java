package zw.epay.core.service;
import org.springframework.http.*; import org.springframework.stereotype.Service; import org.springframework.transaction.annotation.Transactional; import org.springframework.web.client.RestClient; import zw.epay.core.domain.*; import zw.epay.core.repository.*; import java.util.UUID;
@Service public class WebhookDeliveryService {
 private final PaymentEventRepository events; private final WebhookDeliveryRepository deliveries; private final WebhookSignatureService signatures; private final RestClient client=RestClient.builder().build();
 public WebhookDeliveryService(PaymentEventRepository events,WebhookDeliveryRepository deliveries,WebhookSignatureService signatures){this.events=events;this.deliveries=deliveries;this.signatures=signatures;}
 @Transactional public DeliveryResult prepare(UUID checkoutId,String endpoint,String secret){
  var list=events.findByCheckoutSessionIdOrderByCreatedAtAsc(checkoutId);if(list.isEmpty())throw new IllegalArgumentException("PAYMENT_EVENT_NOT_FOUND");
  PaymentEvent e=list.get(list.size()-1);String signature=signatures.sign(e.getPayload(),secret);var d=deliveries.save(new WebhookDelivery(checkoutId,e.getEventType(),endpoint,e.getPayload()));
  return new DeliveryResult(d.getId(),e.getEventReference(),e.getEventType(),endpoint,e.getPayload(),signature,d.getStatus());
 }
 @Transactional public DeliveryResult deliver(UUID deliveryId,String secret){
  var d=deliveries.findById(deliveryId).orElseThrow(()->new IllegalArgumentException("WEBHOOK_DELIVERY_NOT_FOUND"));
  if("DELIVERED".equals(d.getStatus())||"FAILED".equals(d.getStatus()))return result(d,secret);
  String signature=signatures.sign(d.getPayload(),secret);
  try{var r=client.post().uri(d.getEndpoint()).contentType(MediaType.APPLICATION_JSON).header("X-ePay-Signature",signature).body(d.getPayload()).retrieve().toEntity(String.class);d.record(r.getStatusCode().value(),r.getBody(),r.getStatusCode().is2xxSuccessful());}
  catch(Exception ex){d.record(0,ex.getMessage(),false);}
  deliveries.save(d);return result(d,secret);
 }
 @Transactional public int retryDue(String secret){var due=deliveries.findByStatusAndNextAttemptAtLessThanEqual("PENDING",java.time.OffsetDateTime.now(java.time.ZoneOffset.UTC));for(var d:due)deliver(d.getId(),secret);return due.size();}
 private DeliveryResult result(WebhookDelivery d,String secret){String sig=signatures.sign(d.getPayload(),secret);return new DeliveryResult(d.getId(),null,d.getEventType(),d.getEndpoint(),d.getPayload(),sig,d.getStatus());}
 public record DeliveryResult(UUID deliveryId,String eventReference,String eventType,String endpoint,String payload,String signature,String status){}
}