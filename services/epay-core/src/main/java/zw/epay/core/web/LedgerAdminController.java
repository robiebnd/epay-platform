package zw.epay.core.web;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import zw.epay.core.ledger.LedgerIntegrityService;

/** Ledger integrity for operations (ADMIN only, enforced by SecurityConfig on /api/v1/admin/**). */
@RestController
@RequestMapping("/api/v1/admin/ledger")
public class LedgerAdminController {

    private final LedgerIntegrityService integrity;

    public LedgerAdminController(LedgerIntegrityService integrity) {
        this.integrity = integrity;
    }

    @GetMapping("/integrity")
    public LedgerIntegrityService.IntegrityReport integrity() {
        return integrity.verify();
    }
}
