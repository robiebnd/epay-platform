package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.RefundRequest;
import zw.epay.core.api.RefundResponse;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.RefundService;

@RestController
@RequestMapping("/api/v1/payments")
public class RefundController {
    private final RefundService refunds;
    private final CustomerRepository customers;
    private final UserRepository users;

    public RefundController(
            RefundService refunds,
            CustomerRepository customers,
            UserRepository users) {
        this.refunds = refunds;
        this.customers = customers;
        this.users = users;
    }

    @PostMapping("/{paymentNumber}/refunds")
    public RefundResponse refund(
            @PathVariable String paymentNumber,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @RequestHeader("X-Transaction-PIN") String transactionPin,
            @RequestBody RefundRequest request,
            Authentication auth) {
        var user = users.findByUserNumber(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        var customer = customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        return refunds.refund(customer.getId(), paymentNumber, request, idempotencyKey, transactionPin);
    }
}
