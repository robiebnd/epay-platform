package zw.epay.core.web;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.BeneficiaryResponse;
import zw.epay.core.repository.*;
import zw.epay.core.service.BeneficiaryService;
import java.util.*;
@RestController
@RequestMapping("/api/v1/beneficiaries")
public class BeneficiaryController {
 private final BeneficiaryService service; private final UserRepository users; private final CustomerRepository customers;
 public BeneficiaryController(BeneficiaryService service,UserRepository users,CustomerRepository customers){this.service=service;this.users=users;this.customers=customers;}
 @GetMapping
 public List<BeneficiaryResponse> list(Authentication auth){
  var u=users.findByUserNumber(auth.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
  var c=customers.findByUserId(u.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
  return service.list(c.getId());
 }
 @PostMapping
 public BeneficiaryResponse add(@RequestBody zw.epay.core.api.BeneficiaryCreateRequest q,Authentication auth){
  var u=users.findByUserNumber(auth.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
  var c=customers.findByUserId(u.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
  return service.add(c.getId(),q);
 }
}