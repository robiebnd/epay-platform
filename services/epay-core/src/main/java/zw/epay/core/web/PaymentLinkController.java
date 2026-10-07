package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.service.PaymentLinkService;
@RestController @RequestMapping("/api/v1/gateway/payment-links")
public class PaymentLinkController {private final PaymentLinkService service; public PaymentLinkController(PaymentLinkService service){this.service=service;} @PostMapping public PaymentLinkResponse create(@RequestBody PaymentLinkCreateRequest r){return service.create(r);} @GetMapping("/{reference}") public PaymentLinkResponse get(@PathVariable String reference){return service.get(reference);}}
