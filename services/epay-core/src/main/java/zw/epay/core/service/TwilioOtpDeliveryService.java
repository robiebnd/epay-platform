package zw.epay.core.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

/**
 * Sends OTPs through Twilio Programmable Messaging.
 * Credentials are supplied only through server-side environment variables.
 */
@Service
@ConditionalOnProperty(name = "epay.otp.delivery-mode", havingValue = "twilio")
public class TwilioOtpDeliveryService implements OtpDeliveryService {
    private final String accountSid;
    private final String authToken;
    private final String fromNumber;
    private final RestClient restClient;

    public TwilioOtpDeliveryService(
            @Value("${TWILIO_ACCOUNT_SID:}") String accountSid,
            @Value("${TWILIO_AUTH_TOKEN:}") String authToken,
            @Value("${TWILIO_PHONE_NUMBER:}") String fromNumber) {
        this.accountSid = accountSid == null ? "" : accountSid.trim();
        this.authToken = authToken == null ? "" : authToken.trim();
        this.fromNumber = fromNumber == null ? "" : fromNumber.trim();
        this.restClient = RestClient.builder().build();
    }

    @Override
    public void send(String destination, String purpose, String code) {
        if (accountSid.isBlank() || authToken.isBlank() || fromNumber.isBlank()) {
            throw new IllegalStateException("TWILIO_CONFIGURATION_MISSING");
        }
        if (destination == null || !destination.matches("\\+[1-9]\\d{7,14}")) {
            throw new IllegalArgumentException("PHONE_NUMBER_MUST_BE_E164");
        }

        MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
        form.add("To", destination);
        form.add("From", fromNumber);
        form.add("Body", "Your e-Pay verification code is " + code
                + ". It expires in 5 minutes. Do not share this code.");

        try {
            restClient.post()
                    .uri("https://api.twilio.com/2010-04-01/Accounts/{sid}/Messages.json", accountSid)
                    .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                    .headers(headers -> headers.setBasicAuth(accountSid, authToken))
                    .body(form)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException ex) {
            // Do not log credentials, destination numbers, or OTP contents.
            throw new IllegalStateException("TWILIO_SMS_DELIVERY_FAILED_HTTP_" + ex.getStatusCode().value());
        } catch (Exception ex) {
            throw new IllegalStateException("TWILIO_SMS_DELIVERY_FAILED");
        }
    }
}
