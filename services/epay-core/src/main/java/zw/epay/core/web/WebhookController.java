package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.service.WebhookDeliveryService; import java.util.UUID;
@RestController @RequestMapping("/api/v1/gateway/webhooks")
public class WebhookController {
 private final WebhookDeliveryService service; public WebhookController(WebhookDeliveryService service){this.service=service;}
 @PostMapping("/prepare/{checkoutId}") public WebhookDeliveryService.DeliveryResult prepare(@PathVariable UUID checkoutId,@RequestParam String endpoint,@RequestParam String secret){return service.prepare(checkoutId,endpoint,secret);}
 @PostMapping("/deliver/{deliveryId}") public WebhookDeliveryService.DeliveryResult deliver(@PathVariable UUID deliveryId,@RequestParam String secret){return service.deliver(deliveryId,secret);}
 @PostMapping("/retry-due") public int retryDue(@RequestParam String secret){return service.retryDue(secret);}
}