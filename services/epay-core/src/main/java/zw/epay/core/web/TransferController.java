package zw.epay.core.web;
import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.domain.Customer; import zw.epay.core.repository.CustomerRepository; import zw.epay.core.service.TransferService;
@RestController @RequestMapping("/api/v1/transfers") public class TransferController {
 private final TransferService transfers; private final CustomerRepository customers;
 public TransferController(TransferService transfers,CustomerRepository customers){this.transfers=transfers;this.customers=customers;}
 @PostMapping public TransferResponse transfer(@RequestHeader("Idempotency-Key") String idem,@RequestBody TransferRequest request,Authentication auth){Customer c=customers.findByUserId(java.util.UUID.fromString(auth.getName())).orElseThrow();return transfers.transfer(c.getId(),request,idem);}
}
