package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.api.SettlementBatchResponse; import zw.epay.core.service.SettlementService; import java.time.OffsetDateTime;
@RestController @RequestMapping("/api/v1/settlements")
public class SettlementController {private final SettlementService service; public SettlementController(SettlementService service){this.service=service;} @PostMapping("/batches") public SettlementBatchResponse open(@RequestParam String currency,@RequestParam OffsetDateTime start,@RequestParam OffsetDateTime end){return service.open(currency,start,end);} @GetMapping("/batches/{reference}") public SettlementBatchResponse get(@PathVariable String reference){return service.get(reference);}}
