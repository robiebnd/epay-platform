package zw.epay.core.web;
import org.springframework.web.bind.annotation.*; import zw.epay.core.service.RiskService; import java.math.BigDecimal; import java.util.UUID;
@RestController @RequestMapping("/api/v1/risk")
public class RiskController {private final RiskService risk; public RiskController(RiskService risk){this.risk=risk;}
 @PostMapping("/evaluate") public RiskService.RiskDecision evaluate(@RequestParam UUID subjectId,@RequestParam(required=false) UUID transactionId,@RequestParam BigDecimal amount,@RequestParam String currency){return risk.evaluate(subjectId,transactionId,amount,currency);}
}
