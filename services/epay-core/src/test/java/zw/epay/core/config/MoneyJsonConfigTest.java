package zw.epay.core.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MoneyJsonConfigTest {

    private final ObjectMapper mapper = new ObjectMapper()
            .registerModule(new MoneyJsonConfig().decimalAmountModule());

    @AfterEach
    void clear() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void legacyClientsGetPlainNumbers() throws Exception {
        request(null);
        assertEquals("{\"amount\":125.50}", mapper.writeValueAsString(Map.of("amount", new BigDecimal("125.50"))));
        assertEquals("{\"amount\":100}", mapper.writeValueAsString(Map.of("amount", new BigDecimal("1E+2"))));
    }

    @Test
    void versionedClientsGetDecimalStrings() throws Exception {
        request("2026-11-01");
        assertEquals("{\"amount\":\"125.50\"}", mapper.writeValueAsString(Map.of("amount", new BigDecimal("125.50"))));
    }

    @Test
    void olderVersionKeepsNumbers() throws Exception {
        request("2026-01-01");
        assertEquals("{\"amount\":1.10}", mapper.writeValueAsString(Map.of("amount", new BigDecimal("1.10"))));
    }

    @Test
    void stringAndNumberInputsParseExactly() throws Exception {
        record Body(BigDecimal amount) {}
        assertEquals(new BigDecimal("125.50"), mapper.readValue("{\"amount\":\"125.50\"}", Body.class).amount());
        assertEquals(new BigDecimal("0.10"), mapper.readValue("{\"amount\":0.10}", Body.class).amount());
    }

    private static void request(String version) {
        MockHttpServletRequest request = new MockHttpServletRequest();
        if (version != null) {
            request.addHeader(ApiVersion.HEADER, version);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
    }
}
