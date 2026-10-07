package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.service.GatewayService;
@RestController @RequestMapping("/api/v1/gateway")
public class GatewayController {private final GatewayService service; public GatewayController(GatewayService service){this.service=service;}
 @PostMapping("/checkout") public CheckoutResponse checkout(@RequestBody CheckoutCreateRequest r,@RequestHeader("Idempotency-Key") String key){return service.create(r,key);}
 @GetMapping("/checkout/{reference}") public CheckoutResponse get(@PathVariable String reference){return service.get(reference);}
}
