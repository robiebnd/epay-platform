package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.CheckoutAuthorizeRequest;
import zw.epay.core.api.CheckoutPaymentResponse;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.PaymentOrchestrator;

@RestController
@RequestMapping("/api/v1/gateway")
public class PaymentOrchestrationController {
    private final PaymentOrchestrator orchestrator;
    private final UserRepository users;
    private final CustomerRepository customers;

    public PaymentOrchestrationController(PaymentOrchestrator orchestrator, UserRepository users,
                                          CustomerRepository customers) {
        this.orchestrator = orchestrator;
        this.users = users;
        this.customers = customers;
    }

    @PostMapping("/checkout/{reference}/authorize")
    public CheckoutPaymentResponse authorize(@PathVariable String reference,
                                             @RequestBody(required = false) CheckoutAuthorizeRequest request,
                                             Authentication auth) {
        var user = users.findByUserNumber(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        var customer = customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        String pin = request == null ? null : request.transactionPin();
        return orchestrator.authorize(reference, customer.getId(), pin);
    }
}
