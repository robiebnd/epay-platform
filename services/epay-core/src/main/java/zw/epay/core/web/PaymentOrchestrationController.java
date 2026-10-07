package zw.epay.core.web;
import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import zw.epay.core.api.CheckoutPaymentResponse; import zw.epay.core.repository.*; import zw.epay.core.service.PaymentOrchestrator; import java.util.UUID;
@RestController @RequestMapping("/api/v1/gateway")
public class PaymentOrchestrationController {
 private final PaymentOrchestrator orchestrator; private final UserRepository users; private final CustomerRepository customers;
 public PaymentOrchestrationController(PaymentOrchestrator orchestrator,UserRepository users,CustomerRepository customers){this.orchestrator=orchestrator;this.users=users;this.customers=customers;}
 @PostMapping("/checkout/{reference}/authorize")
 public CheckoutPaymentResponse authorize(@PathVariable String reference,Authentication auth){var u=users.findByUserNumber(auth.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));var c=customers.findByUserId(u.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));return orchestrator.authorize(reference,c.getId());}
}