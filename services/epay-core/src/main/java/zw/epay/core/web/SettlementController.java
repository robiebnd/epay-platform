package zw.epay.core.web;
import org.springframework.format.annotation.DateTimeFormat; import org.springframework.web.bind.annotation.*; import zw.epay.core.api.*; import zw.epay.core.service.*; import java.time.OffsetDateTime; import java.util.List;
@RestController @RequestMapping("/api/v1/settlement")
public class SettlementController {
 private final SettlementService settlements; private final SettlementReconciliationService reconciliation;
 public SettlementController(SettlementService settlements,SettlementReconciliationService reconciliation){this.settlements=settlements;this.reconciliation=reconciliation;}
 @PostMapping("/batches") public SettlementBatchResponse open(@RequestParam String currency,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) OffsetDateTime start,@RequestParam @DateTimeFormat(iso=DateTimeFormat.ISO.DATE_TIME) OffsetDateTime end){return settlements.open(currency,start,end);}
 @PostMapping("/batches/{ref}/build") public SettlementBatchResponse build(@PathVariable String ref){return settlements.build(ref);}
 @PostMapping("/batches/{ref}/complete") public SettlementBatchResponse complete(@PathVariable String ref){return settlements.complete(ref);}
 @GetMapping("/batches/{ref}") public SettlementBatchResponse get(@PathVariable String ref){return settlements.get(ref);}
 @PostMapping("/batches/{ref}/reconcile") public List<SettlementExceptionResponse> reconcile(@PathVariable String ref){return reconciliation.reconcile(ref);}
}