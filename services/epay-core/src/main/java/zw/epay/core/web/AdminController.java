package zw.epay.core.web;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import org.springframework.web.bind.annotation.RequestParam;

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

    @GetMapping("/users")
    public Map<String, Object> users(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safePage = Math.max(0, Math.min(page, 100000));
        int safeSize = Math.max(1, Math.min(size, 100));
        int offset = safePage * safeSize;
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT user_number AS \"userNumber\", user_type AS \"userType\", status, created_at AS \"createdAt\" " +
                "FROM epay_identity.users ORDER BY created_at DESC, user_number ASC LIMIT ? OFFSET ?",
                safeSize, offset);
        long total = count("SELECT COUNT(*) FROM epay_identity.users");
        return Map.of("items", rows, "page", safePage, "size", safeSize, "total", total);
    }

    @GetMapping("/audit-events")
    public Map<String, Object> auditEvents(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        int safePage = Math.max(0, Math.min(page, 100000));
        int safeSize = Math.max(1, Math.min(size, 100));
        int offset = safePage * safeSize;
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT event_id AS \"eventId\", actor_type AS \"actorType\", action, " +
                "resource_type AS \"resourceType\", created_at AS \"createdAt\", correlation_id AS \"correlationId\" " +
                "FROM epay_audit.events ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?",
                safeSize, offset);
        long total = count("SELECT COUNT(*) FROM epay_audit.events");
        return Map.of("items", rows, "page", safePage, "size", safeSize, "total", total);
    }


    @GetMapping("/payments")
    public Map<String, Object> payments(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "25") int size) {
        int safePage = Math.max(0, Math.min(page, 100000));
        int safeSize = Math.max(1, Math.min(size, 100));
        int offset = safePage * safeSize;
        List<Map<String, Object>> rows = jdbc.queryForList(
                "SELECT payment_number AS \"paymentNumber\", status, channel, payment_method AS \"paymentMethod\", " +
                "amount, fee_amount AS \"feeAmount\", tax_amount AS \"taxAmount\", total_amount AS \"totalAmount\", " +
                "currency_code AS \"currencyCode\", reference, created_at AS \"createdAt\", completed_at AS \"completedAt\" " +
                "FROM epay_payment.payments ORDER BY created_at DESC, id DESC LIMIT ? OFFSET ?",
                safeSize, offset);
        long total = count("SELECT COUNT(*) FROM epay_payment.payments");
        return Map.of("items", rows, "page", safePage, "size", safeSize, "total", total);
    }

    private long count(String sql) {
        Long value = jdbc.queryForObject(sql, Long.class);
        return value == null ? 0L : value;
    }
}
