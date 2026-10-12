package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.AgentWithdrawalResponse;
import zw.epay.core.api.WithdrawalRedeemRequest;
import zw.epay.core.api.WithdrawalResponse;
import zw.epay.core.service.WithdrawalService;
import java.util.List;

@RestController
@RequestMapping("/api/v1/agent/cashouts")
public class CashoutAgentController {
    private final WithdrawalService withdrawals;
    public CashoutAgentController(WithdrawalService withdrawals) { this.withdrawals = withdrawals; }

    @GetMapping
    public List<AgentWithdrawalResponse> queue(Authentication authentication) {
        return withdrawals.agentQueue(authentication.getName());
    }

    @PostMapping("/redeem")
    public WithdrawalResponse redeem(@RequestBody WithdrawalRedeemRequest request, Authentication authentication) {
        return withdrawals.redeemForAgent(authentication.getName(), request);
    }
}
