package zw.epay.core.web;

import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.*;
import zw.epay.core.domain.Provider;
import zw.epay.core.domain.ProviderTransaction;
import zw.epay.core.service.*;

@RestController
@RequestMapping("/api/v1/providers")
public class ProviderController {
    private final ProviderService providers;
    private final ProviderTransactionService transactions;

    public ProviderController(ProviderService providers, ProviderTransactionService transactions) {
        this.providers = providers;
        this.transactions = transactions;
    }

    @PostMapping
    public Provider register(@RequestBody ProviderCreateRequest r) { return providers.register(r); }

    @GetMapping("/{code}")
    public Provider get(@PathVariable String code) { return providers.get(code); }

    @PostMapping("/transactions")
    public ProviderTransactionResponse record(@RequestBody ProviderTransactionRequest r) {
        return transactions.record(r);
    }
}
