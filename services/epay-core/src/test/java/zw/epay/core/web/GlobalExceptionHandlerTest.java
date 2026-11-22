package zw.epay.core.web;

import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class GlobalExceptionHandlerTest {

    @RestController
    static class Probe {
        @GetMapping("/bad") String bad() { throw new IllegalArgumentException("INVALID_AMOUNT"); }
        @GetMapping("/missing") String missing() { throw new IllegalArgumentException("WALLET_NOT_FOUND"); }
        @GetMapping("/funds") String funds() { throw new IllegalStateException("INSUFFICIENT_FUNDS"); }
        @GetMapping("/leak") String leak() { throw new IllegalArgumentException("For input string: \"abc\" at org.secret.Internal"); }
        @GetMapping("/boom") String boom() { throw new NullPointerException("password=hunter2"); }
        @GetMapping("/header") String header(@RequestHeader("Idempotency-Key") String key) { return key; }
    }

    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new Probe())
            .setControllerAdvice(new GlobalExceptionHandler())
            .addFilters(new RequestIdFilter())
            .build();

    @Test
    void domainCodeBecomesProblemDocument() throws Exception {
        mvc.perform(get("/bad"))
                .andExpect(status().isBadRequest())
                .andExpect(content().contentTypeCompatibleWith("application/problem+json"))
                .andExpect(jsonPath("$.code").value("INVALID_AMOUNT"))
                .andExpect(jsonPath("$.error").value("INVALID_AMOUNT"))
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.type").value("https://docs.epay.co.zw/errors/invalid_amount"))
                .andExpect(jsonPath("$.title").value("Invalid amount"))
                .andExpect(jsonPath("$.request_id").value(org.hamcrest.Matchers.startsWith("req_")))
                .andExpect(header().exists(RequestIdFilter.HEADER));
    }

    @Test
    void notFoundCodesReturn404() throws Exception {
        mvc.perform(get("/missing")).andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("WALLET_NOT_FOUND"));
    }

    @Test
    void businessConflictReturns409() throws Exception {
        mvc.perform(get("/funds")).andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("INSUFFICIENT_FUNDS"));
    }

    @Test
    void internalMessagesNeverReachTheClient() throws Exception {
        mvc.perform(get("/leak"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("org.secret"))));
        mvc.perform(get("/boom"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("INTERNAL_ERROR"))
                .andExpect(content().string(org.hamcrest.Matchers.not(org.hamcrest.Matchers.containsString("hunter2"))));
    }

    @Test
    void missingHeaderNamesTheHeader() throws Exception {
        mvc.perform(get("/header")).andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("IDEMPOTENCY_KEY_REQUIRED"));
    }
}
