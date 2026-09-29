package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.BeneficiaryCreateRequest;
import zw.epay.core.api.BeneficiaryResponse;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.service.BeneficiaryService;
import zw.epay.core.service.FinancialEventService;
import zw.epay.core.service.TransactionPinService;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/beneficiaries")
public class BeneficiaryController {
    private final BeneficiaryService service;
    private final UserRepository users;
    private final CustomerRepository customers;
    private final TransactionPinService pins;
    private final FinancialEventService events;

    public BeneficiaryController(
        BeneficiaryService service,
        UserRepository users,
        CustomerRepository customers,
        TransactionPinService pins,
        FinancialEventService events
    ) {
        this.service = service;
        this.users = users;
        this.customers = customers;
        this.pins = pins;
        this.events = events;
    }

    @GetMapping
    public List<BeneficiaryResponse> list(Authentication auth) {
        var user = users.findByUserNumber(auth.getName())
            .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        var customer = customers.findByUserId(user.getId())
            .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));
        return service.list(customer.getId());
    }

    @PostMapping
    public BeneficiaryResponse add(
        @RequestBody BeneficiaryCreateRequest request,
        @RequestHeader("X-Transaction-PIN") String pin,
        Authentication auth
    ) {
        var user = users.findByUserNumber(auth.getName())
            .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        pins.verify(user.getId(), pin);

        var customer = customers.findByUserId(user.getId())
            .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));

        var result = service.add(customer.getId(), request);
        events.record(
            "BENEFICIARY_ADDED",
            "BENEFICIARY",
            UUID.fromString(result.id()),
            user.getId(),
            "{\"walletNumber\":\"" + result.walletNumber() + "\",\"nickname\":\"" +
                result.nickname().replace("\\", "\\\\").replace("\"", "\\\"") + "\"}"
        );
        return result;
    }

    @DeleteMapping("/{beneficiaryId}")
    public BeneficiaryResponse deactivate(
        @PathVariable UUID beneficiaryId,
        @RequestHeader("X-Transaction-PIN") String pin,
        Authentication auth
    ) {
        var user = users.findByUserNumber(auth.getName())
            .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        pins.verify(user.getId(), pin);

        var customer = customers.findByUserId(user.getId())
            .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND"));

        var result = service.deactivate(customer.getId(), beneficiaryId);
        events.record(
            "BENEFICIARY_DEACTIVATED",
            "BENEFICIARY",
            beneficiaryId,
            user.getId(),
            "{\"walletNumber\":\"" + result.walletNumber() + "\"}"
        );
        return result;
    }
}
