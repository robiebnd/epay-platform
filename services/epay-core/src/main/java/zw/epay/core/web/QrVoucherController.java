package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import java.util.List;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.QrVoucherClaimRequest;
import zw.epay.core.api.QrVoucherCreateRequest;
import zw.epay.core.api.QrVoucherResponse;
import zw.epay.core.service.QrVoucherService;

@RestController
@RequestMapping("/api/v1/qr-vouchers")
public class QrVoucherController {
    private final QrVoucherService service;
    public QrVoucherController(QrVoucherService service) { this.service = service; }

    @PostMapping
    public QrVoucherResponse create(@RequestHeader("Idempotency-Key") String idempotencyKey,
                                    @RequestBody QrVoucherCreateRequest request,
                                    Authentication authentication) {
        return service.create(authentication.getName(), idempotencyKey, request);
    }

    @GetMapping
    public List<QrVoucherResponse> history(Authentication authentication) {
        return service.history(authentication.getName());
    }

    @PostMapping("/claim")
    public QrVoucherResponse claim(@RequestBody QrVoucherClaimRequest request,
                                   Authentication authentication) {
        return service.claim(authentication.getName(), request);
    }

    @PostMapping("/{reference}/cancel")
    public QrVoucherResponse cancel(@PathVariable String reference, Authentication authentication) {
        return service.cancel(authentication.getName(), reference);
    }

    @GetMapping("/{reference}")
    public QrVoucherResponse get(@PathVariable String reference) {
        return service.get(reference);
    }
}