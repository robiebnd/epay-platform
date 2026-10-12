package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.WithdrawalCreateRequest;
import zw.epay.core.api.WithdrawalResponse;
import zw.epay.core.service.WithdrawalService;
import java.util.List;

@RestController
@RequestMapping("/api/v1/withdrawals")
public class WithdrawalController {
    private final WithdrawalService service;
    public WithdrawalController(WithdrawalService service) { this.service = service; }

    @PostMapping
    public WithdrawalResponse create(@RequestHeader("Idempotency-Key") String key,
            @RequestBody WithdrawalCreateRequest request, Authentication auth) {
        return service.create(auth.getName(), key, request);
    }

    @GetMapping
    public List<WithdrawalResponse> history(Authentication auth) {
        return service.history(auth.getName());
    }

    @PostMapping("/{reference}/cancel")
    public WithdrawalResponse cancel(@PathVariable String reference, Authentication auth) {
        return service.cancel(auth.getName(), reference);
    }
}
