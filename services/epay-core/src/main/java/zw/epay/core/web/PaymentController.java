package zw.epay.core.web;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.PaymentDetailResponse;
import zw.epay.core.repository.*;
import zw.epay.core.service.PaymentQueryService;
@RestController
@RequestMapping("/api/v1/payments")
public class PaymentController {
 private final PaymentQueryService payments; private final UserRepository users; private final CustomerRepository customers;
 public PaymentController(PaymentQueryService payments,UserRepository users,CustomerRepository customers){this.payments=payments;this.users=users;this.customers=customers;}
 @GetMapping("/{paymentNumber}")
 public PaymentDetailResponse get(@PathVariable String paymentNumber,Authentication auth){
  var u=users.findByUserNumber(auth.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
  var c=customers.findByUserId(u.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
  return payments.getCustomerPayment(c.getId(),paymentNumber);
 }
}