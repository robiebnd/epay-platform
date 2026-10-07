package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.domain.*; import zw.epay.core.service.BusinessService; import java.util.List;
@RestController @RequestMapping("/api/v1/business")
public class BusinessController {private final BusinessService service; public BusinessController(BusinessService service){this.service=service;}
 @PostMapping("/payouts") public Payout payout(@RequestBody PayoutCreateRequest r,@RequestHeader("Idempotency-Key") String key){return service.createPayout(r,key);}
 @PostMapping("/invoices") public Invoice invoice(@RequestBody InvoiceCreateRequest r){return service.createInvoice(r);}
 @GetMapping("/invoices") public List<Invoice> invoices(@RequestParam String merchantNumber){return service.invoices(merchantNumber);}
}
