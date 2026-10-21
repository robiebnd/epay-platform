package zw.epay.core.web;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Read-only overview for the administrative workspace.
 * Access is restricted to ADMIN by SecurityConfig; no client-supplied role is trusted.
 */
@RestController
@RequestMapping("/api/v1/admin")
public class AdminController {

    private final JdbcTemplate jdbc;

    public AdminController(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @GetMapping("/overview")
    public Map<String, Long> overview() {
        return Map.of(
                "users", count("SELECT COUNT(*) FROM epay_identity.users"),
                "customers", count("SELECT COUNT(*) FROM epay_customer.customers"),
                "wallets", count("SELECT COUNT(*) FROM epay_wallet.wallets"),
                "payments", count("SELECT COUNT(*) FROM epay_payment.payments"),
                "ledgerTransactions", count("SELECT COUNT(*) FROM epay_ledger.transactions")
        );
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }
}
