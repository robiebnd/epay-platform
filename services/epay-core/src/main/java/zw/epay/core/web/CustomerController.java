package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;

@RestController
@RequestMapping("/api/v1/customers")
public class CustomerController {
    private final UserRepository users;
    private final CustomerRepository customers;

    public CustomerController(UserRepository users, CustomerRepository customers) {
        this.users = users;
        this.customers = customers;
    }

    @GetMapping("/me")
    public CustomerResponse me(Authentication authentication) {
        var user = users.findByUserNumber(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        var customer = customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        return new CustomerResponse(
                customer.getFirstName(),
                customer.getLastName(),
                customer.getCustomerNumber()
        );
    }

    public record CustomerResponse(String firstName, String lastName, String customerNumber) {}
}
