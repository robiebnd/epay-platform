package zw.epay.core.qr;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class EmvQrEncoderTest {

    @Test
    void crcMatchesTheCcittFalseCheckValue() {
        // Standard check value for CRC-16/CCITT-FALSE over "123456789".
        assertEquals("29B1", EmvQrEncoder.crc16("123456789"));
    }

    @Test
    void dynamicQrHasCorrectStructureAndValidCrc() {
        String payload = EmvQrEncoder.encode(new EmvQrEncoder.MerchantQr(true, "MER-1001", "5411", "USD",
                new BigDecimal("125.50"), "Harare Fresh Grocers", null, "QR-ABC123"));

        Map<String, String> tags = parse(payload);
        assertEquals("01", tags.get("00"));
        assertEquals("12", tags.get("01"), "dynamic QR uses point of initiation 12");
        assertEquals("5411", tags.get("52"));
        assertEquals("840", tags.get("53"));
        assertEquals("125.5", tags.get("54"));
        assertEquals("ZW", tags.get("58"));
        assertEquals("Harare Fresh Grocers", tags.get("59"));
        assertEquals("HARARE", tags.get("60"));
        Map<String, String> account = parse(tags.get("26"));
        assertEquals(EmvQrEncoder.EPAY_GUI, account.get("00"));
        assertEquals("MER-1001", account.get("01"));
        assertEquals("QR-ABC123", parse(tags.get("62")).get("05"));
        assertTrue(EmvQrEncoder.hasValidCrc(payload));
    }

    @Test
    void staticQrWithoutAmount() {
        String payload = EmvQrEncoder.encode(new EmvQrEncoder.MerchantQr(false, "MER-1", null, "ZWG", null,
                "Café Ñandú", "Bulawayo", null));
        Map<String, String> tags = parse(payload);
        assertEquals("11", tags.get("01"));
        assertNull(tags.get("54"));
        assertEquals("924", tags.get("53"));
        assertEquals("5999", tags.get("52"), "invalid MCC falls back to 5999");
        assertEquals("Cafe Nandu", tags.get("59"), "accents removed for the EMVCo character set");
        assertTrue(EmvQrEncoder.hasValidCrc(payload));
    }

    @Test
    void tamperedPayloadFailsCrc() {
        String payload = EmvQrEncoder.encode(new EmvQrEncoder.MerchantQr(true, "MER-1", "5411", "USD",
                new BigDecimal("10.00"), "Shop", null, "R1"));
        assertFalse(EmvQrEncoder.hasValidCrc(payload.replace("5402", "5403").replace("10", "99")));
    }

    @Test
    void longNamesAreTruncatedToEmvLimits() {
        String payload = EmvQrEncoder.encode(new EmvQrEncoder.MerchantQr(false, "MER-1", null, "USD", null,
                "A very long merchant trading name that exceeds limits", null, null));
        assertTrue(parse(payload).get("59").length() <= 25);
    }

    @Test
    void dynamicRequiresAmount() {
        assertThrows(IllegalArgumentException.class, () -> EmvQrEncoder.encode(
                new EmvQrEncoder.MerchantQr(true, "MER-1", null, "USD", null, "Shop", null, null)));
    }

    private static Map<String, String> parse(String tlv) {
        Map<String, String> out = new LinkedHashMap<>();
        int i = 0;
        while (i < tlv.length()) {
            String id = tlv.substring(i, i + 2);
            int len = Integer.parseInt(tlv.substring(i + 2, i + 4));
            out.put(id, tlv.substring(i + 4, i + 4 + len));
            i += 4 + len;
        }
        return out;
    }
}
