package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Component;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;

import java.util.UUID;

/** Resolves the signed-in user's customer ID for controllers. */
@Component
public class CurrentCustomer {
    private final UserRepository users;
    private final CustomerRepository customers;

    public CurrentCustomer(UserRepository users, CustomerRepository customers) {
        this.users = users;
        this.customers = customers;
    }

    public UUID id(Authentication auth) {
        var user = users.findByUserNumber(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        return customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND")).getId();
    }
}
