package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.StatementResponse;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.StatementService;

@RestController
@RequestMapping("/api/v1/wallets/me/statement")
public class StatementController {
    private final StatementService statements;
    private final UserRepository users;
    private final CustomerRepository customers;

    public StatementController(StatementService statements, UserRepository users, CustomerRepository customers) {
        this.statements = statements;
        this.users = users;
        this.customers = customers;
    }

    @GetMapping
    public StatementResponse statement(
            @RequestParam(defaultValue = "USD") String currencyCode,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size,
            Authentication authentication) {

        var user = users.findByUserNumber(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        var customer = customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));

        return statements.getCustomerStatement(customer.getId(), currencyCode, page, size);
    }
}
