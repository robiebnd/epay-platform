package zw.epay.core.web;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.repository.CustomerRepository;
import zw.epay.core.repository.UserRepository;
import zw.epay.core.webhook.WebhookEndpointService;

import java.util.List;
import java.util.UUID;

/** Merchant webhook endpoints. Only the merchant's owner can see or change them. */
@RestController
@RequestMapping("/api/v1/merchants/{merchantNumber}/webhook-endpoints")
public class WebhookEndpointController {

    private final WebhookEndpointService service;
    private final UserRepository users;
    private final CustomerRepository customers;

    public WebhookEndpointController(WebhookEndpointService service, UserRepository users, CustomerRepository customers) {
        this.service = service;
        this.users = users;
        this.customers = customers;
    }

    public record CreateEndpointRequest(String url) {}

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public WebhookEndpointService.CreatedEndpoint create(@PathVariable String merchantNumber,
                                                        @RequestBody CreateEndpointRequest request,
                                                        Authentication auth) {
        return service.create(merchantNumber, customerId(auth), request == null ? null : request.url());
    }

    @GetMapping
    public List<WebhookEndpointService.EndpointView> list(@PathVariable String merchantNumber, Authentication auth) {
        return service.list(merchantNumber, customerId(auth));
    }

    @DeleteMapping("/{endpointReference}")
    public WebhookEndpointService.EndpointView disable(@PathVariable String merchantNumber,
                                                       @PathVariable String endpointReference,
                                                       Authentication auth) {
        return service.disable(merchantNumber, customerId(auth), endpointReference);
    }

    @GetMapping("/{endpointReference}/deliveries")
    public List<WebhookEndpointService.DeliveryView> deliveries(@PathVariable String merchantNumber,
                                                               @PathVariable String endpointReference,
                                                               Authentication auth) {
        return service.deliveries(merchantNumber, customerId(auth), endpointReference);
    }

    @PostMapping("/{endpointReference}/deliveries/{deliveryId}/replay")
    public WebhookEndpointService.DeliveryView replay(@PathVariable String merchantNumber,
                                                      @PathVariable String endpointReference,
                                                      @PathVariable UUID deliveryId,
                                                      Authentication auth) {
        return service.replay(merchantNumber, customerId(auth), endpointReference, deliveryId);
    }

    private UUID customerId(Authentication auth) {
        var user = users.findByUserNumber(auth.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));
        return customers.findByUserId(user.getId())
                .orElseThrow(() -> new IllegalArgumentException("CUSTOMER_NOT_FOUND")).getId();
    }
}
