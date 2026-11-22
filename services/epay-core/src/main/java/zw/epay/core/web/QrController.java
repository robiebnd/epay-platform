package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.QrCreateRequest;
import zw.epay.core.api.QrResponse;
import zw.epay.core.service.QrService;

@RestController
@RequestMapping("/api/v1/qr")
public class QrController {
    private final QrService service;
    private final CurrentCustomer currentCustomer;

    public QrController(QrService service, CurrentCustomer currentCustomer) {
        this.service = service;
        this.currentCustomer = currentCustomer;
    }

    @PostMapping
    public QrResponse create(@RequestBody QrCreateRequest r, Authentication auth) {
        return service.create(r, currentCustomer.id(auth));
    }

    @GetMapping("/{reference}")
    public QrResponse get(@PathVariable String reference) {
        return service.get(reference);
    }
}
