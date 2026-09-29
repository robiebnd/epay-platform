package zw.epay.core.web;

import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;
import zw.epay.core.api.PinRequest;
import zw.epay.core.api.PinResponse;
import zw.epay.core.domain.Credential;
import zw.epay.core.repository.CredentialRepository;
import zw.epay.core.repository.UserRepository;

@RestController
@RequestMapping("/api/v1/security")
public class TransactionSecurityController {
    private final UserRepository users;
    private final CredentialRepository credentials;
    private final PasswordEncoder encoder;

    public TransactionSecurityController(UserRepository users, CredentialRepository credentials, PasswordEncoder encoder) {
        this.users = users;
        this.credentials = credentials;
        this.encoder = encoder;
    }

    @PostMapping("/transaction-pin")
    public PinResponse setTransactionPin(@RequestBody PinRequest request, Authentication authentication) {
        validatePin(request.pin());
        var user = users.findByUserNumber(authentication.getName())
                .orElseThrow(() -> new IllegalArgumentException("USER_NOT_FOUND"));

        var existing = credentials.findByUserIdAndCredentialType(user.getId(), "TRANSACTION_PIN");
        var credential = existing.orElseGet(() ->
                new Credential(user.getId(), "TRANSACTION_PIN", encoder.encode(request.pin()), "ACTIVE"));

        if (existing.isPresent()) {
            throw new IllegalStateException("TRANSACTION_PIN_ALREADY_SET");
        }

        credentials.save(credential);
        return new PinResponse("TRANSACTION_PIN_SET");
    }

    private void validatePin(String pin) {
        if (pin == null || !pin.matches("\\d{4,6}")) {
            throw new IllegalArgumentException("TRANSACTION_PIN_MUST_BE_4_TO_6_DIGITS");
        }
    }
}
