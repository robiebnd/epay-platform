package zw.epay.core.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Sends OTPs through Twilio Programmable Messaging.
 * Credentials are supplied only through server-side environment variables.
 */
@Service
@ConditionalOnProperty(name = "epay.otp.delivery-mode", havingValue = "twilio")
public class TwilioOtpDeliveryService implements OtpDeliveryService {
    private static final Logger log = LoggerFactory.getLogger(TwilioOtpDeliveryService.class);
    private static final ObjectMapper JSON = new ObjectMapper();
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
            // Log only Twilio's numeric error code; never log credentials, phone numbers, or OTP content.
            String twilioCode = "UNKNOWN";
            try {
                JsonNode response = JSON.readTree(ex.getResponseBodyAsString());
                if (response.hasNonNull("code")) {
                    twilioCode = response.get("code").asText().replaceAll("[^0-9]", "");
                }
            } catch (Exception ignored) {
                // Keep the failure safe and useful even if Twilio returns a non-JSON body.
            }
            log.warn("Twilio rejected OTP message: httpStatus={}, twilioCode={}",
                    ex.getStatusCode().value(), twilioCode);
            throw new IllegalStateException("TWILIO_SMS_DELIVERY_FAILED_HTTP_"
                    + ex.getStatusCode().value() + "_CODE_" + (twilioCode.isBlank() ? "UNKNOWN" : twilioCode));
        } catch (Exception ex) {
            log.error("Twilio OTP delivery failed before a successful response: exceptionType={}",
                    ex.getClass().getSimpleName());
            throw new IllegalStateException("TWILIO_SMS_DELIVERY_FAILED");
        }
    }
}
