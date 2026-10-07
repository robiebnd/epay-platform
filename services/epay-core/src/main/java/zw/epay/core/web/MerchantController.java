package zw.epay.core.web;
import org.springframework.security.core.Authentication; import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.repository.*; import zw.epay.core.service.MerchantService;
@RestController @RequestMapping("/api/v1/merchants")
public class MerchantController {
 private final MerchantService service; private final UserRepository users; private final CustomerRepository customers;
 public MerchantController(MerchantService service,UserRepository users,CustomerRepository customers){this.service=service;this.users=users;this.customers=customers;}
 @PostMapping public MerchantResponse create(@RequestBody MerchantCreateRequest r,Authentication auth){var u=users.findByUserNumber(auth.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));var c=customers.findByUserId(u.getId()).orElseThrow(()->new IllegalArgumentException("CUSTOMER_NOT_FOUND"));return service.create(r,c.getId());}
 @GetMapping("/{merchantNumber}") public MerchantResponse get(@PathVariable String merchantNumber){return service.get(merchantNumber);}
}