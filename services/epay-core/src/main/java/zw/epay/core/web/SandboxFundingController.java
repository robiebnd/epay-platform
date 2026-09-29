package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.FundingRequest;
import zw.epay.core.api.FundingResponse;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.SandboxFundingService;

@RestController
@RequestMapping("/api/v1/sandbox/funding")
public class SandboxFundingController {
    private final SandboxFundingService funding;
    private final CustomerRepository customers;
    private final UserRepository users;

    public SandboxFundingController(
            SandboxFundingService funding,
            CustomerRepository customers,
            UserRepository users) {
        this.funding = funding;
        this.customers = customers;
        this.users = users;
    }

    @PostMapping
    public FundingResponse fund(
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestBody FundingRequest request,
            Authentication auth) {
        var user = users.findByUserNumber(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        var customer = customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        return funding.fund(customer.getId(), request, idempotencyKey);
    }
}
