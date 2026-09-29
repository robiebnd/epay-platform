package zw.epay.core.web;

import org.springframework.security.core.Authentication;

import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.PinRequest;
import zw.epay.core.api.PinResponse;


import zw.epay.core.repository.UserRepository;

@RestController
@RequestMapping("/api/v1/security")
public class TransactionSecurityController {
    private final UserRepository users;
    private final zw.epay.core.service.TransactionPinService pins;

    public TransactionSecurityController(UserRepository users, zw.epay.core.service.TransactionPinService pins) { this.users=users; this.pins=pins; }

    @PostMapping("/transaction-pin")
    public PinResponse setTransactionPin(@RequestBody PinRequest request, Authentication authentication) {
        var user=users.findByUserNumber(authentication.getName()).orElseThrow(()->new IllegalArgumentException("USER_NOT_FOUND"));
        pins.set(user.getId(),request.pin()); return new PinResponse("TRANSACTION_PIN_SET");
    }

}