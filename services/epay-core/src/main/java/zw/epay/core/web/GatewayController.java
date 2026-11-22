package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.CheckoutCreateRequest;
import zw.epay.core.api.CheckoutResponse;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.GatewayService;

@RestController
@RequestMapping("/api/v1/gateway")
public class GatewayController {
    private final GatewayService service;
    private final UserRepository users;
    private final CustomerRepository customers;

    public GatewayController(GatewayService service, UserRepository users, CustomerRepository customers) {
        this.service = service;
        this.users = users;
        this.customers = customers;
    }

    @PostMapping("/checkout")
    public CheckoutResponse checkout(@RequestBody CheckoutCreateRequest r,
                                     @RequestHeader("Idempotency-Key") String key,
                                     Authentication auth) {
        var user = users.findByUserNumber(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        var customer = customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        return service.create(r, key, customer.getId());
    }

    @GetMapping("/checkout/{reference}")
    public CheckoutResponse get(@PathVariable String reference) {
        return service.get(reference);
    }
}
