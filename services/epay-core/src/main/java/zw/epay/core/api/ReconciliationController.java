package zw.epay.core.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import zw.epay.core.service.ReconciliationService;

@RestController
@RequestMapping("/api/v1/admin/reconciliation")
public class ReconciliationController {
    private final ReconciliationService reconciliation;

    public ReconciliationController(ReconciliationService reconciliation) {
        this.reconciliation = reconciliation;
    }

    @GetMapping
    public ReconciliationResponse reconcile() {
        return reconciliation.reconcile();
    }
}
