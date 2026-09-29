package zw.epay.core.web;
import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.repository.*; import zw.epay.core.service.TransferService;
@RestController @RequestMapping("/api/v1/transfers") public class TransferController {
 private final TransferService transfers; private final CustomerRepository customers; private final UserRepository users;
 public TransferController(TransferService transfers,CustomerRepository customers,UserRepository users){this.transfers=transfers;this.customers=customers;this.users=users;}
 @PostMapping public TransferResponse transfer(@RequestHeader("Idempotency-Key") String idem,@RequestBody TransferRequest request,Authentication auth){var user=users.findByUserNumber(auth.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));var c=customers.findByUserId(user.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));return transfers.transfer(c.getId(),request,idem);}
}
