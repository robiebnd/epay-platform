package zw.epay.core.api;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import zw.epay.core.domain.Customer;
import zw.epay.core.domain.IdentityUser;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.StatementService;

@RestController
@RequestMapping("/api/v1/wallets")
public class StatementController {
    private final UserRepository users;
    private final CustomerRepository customers;
    private final StatementService statements;

    public StatementController(
            UserRepository users,
            CustomerRepository customers,
            StatementService statements) {
        this.users = users;
        this.customers = customers;
        this.statements = statements;
    }

    @GetMapping("/me/statement")
    public StatementResponse statement(
            Authentication authentication,
            @RequestParam(defaultValue = "USD") String currency,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {

        IdentityUser user = users.findByUserNumber(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));

        Customer customer = customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));

        return statements.getCustomerStatement(customer.getId(), currency, page, size);
    }
}
