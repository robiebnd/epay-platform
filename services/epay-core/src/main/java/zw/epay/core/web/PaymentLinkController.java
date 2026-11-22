package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.PaymentLinkCreateRequest;
import zw.epay.core.api.PaymentLinkResponse;
import zw.epay.core.service.PaymentLinkService;

@RestController
@RequestMapping("/api/v1/gateway/payment-links")
public class PaymentLinkController {
    private final PaymentLinkService service;
    private final CurrentCustomer currentCustomer;

    public PaymentLinkController(PaymentLinkService service, CurrentCustomer currentCustomer) {
        this.service = service;
        this.currentCustomer = currentCustomer;
    }

    @PostMapping
    public PaymentLinkResponse create(@RequestBody PaymentLinkCreateRequest r, Authentication auth) {
        return service.create(r, currentCustomer.id(auth));
    }

    @GetMapping("/{reference}")
    public PaymentLinkResponse get(@PathVariable String reference) {
        return service.get(reference);
    }
}
