package zw.epay.core.qr;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import java.util.Currency;
import java.util.Locale;

/**
 * EMVCo Merchant-Presented Mode QR payload encoder (EMV QRCPS-MPM), as required for interoperable QR
 * under the RBZ QR Code Payment Guidelines (March 2026).
 *
 * <p>Each data object is ID (2 digits) + length (2 digits) + value. The payload ends with tag 63, a
 * CRC-16/CCITT-FALSE checksum over the whole payload including "6304", so any scanning app can
 * validate it. Field values are restricted to the EMVCo alphanumeric-special character set.
 */
public final class EmvQrEncoder {

    /** Globally unique identifier for e-Pay merchant account information (template 26). */
    public static final String EPAY_GUI = "ZW.CO.EPAY";

    private EmvQrEncoder() {
    }

    public record MerchantQr(boolean dynamic, String merchantNumber, String mcc, String currencyCode,
                             BigDecimal amount, String merchantName, String merchantCity, String reference) {}

    public static String encode(MerchantQr qr) {
        if (qr.dynamic() && qr.amount() == null) {
            throw new IllegalArgumentException("DYNAMIC_QR_REQUIRES_AMOUNT");
        }
        StringBuilder p = new StringBuilder();
        p.append(tlv("00", "01"));
        p.append(tlv("01", qr.dynamic() ? "12" : "11"));
        p.append(tlv("26", tlv("00", EPAY_GUI) + tlv("01", clean(qr.merchantNumber(), 25))));
        p.append(tlv("52", mcc(qr.mcc())));
        p.append(tlv("53", numericCurrency(qr.currencyCode())));
        if (qr.amount() != null) {
            if (qr.amount().signum() <= 0) {
                throw new IllegalArgumentException("INVALID_QR_AMOUNT");
            }
            String amount = qr.amount().stripTrailingZeros().toPlainString();
            if (amount.length() > 13) {
                throw new IllegalArgumentException("INVALID_QR_AMOUNT");
            }
            p.append(tlv("54", amount));
        }
        p.append(tlv("58", "ZW"));
        p.append(tlv("59", required(clean(qr.merchantName(), 25), "MERCHANT_NAME_REQUIRED")));
        p.append(tlv("60", required(clean(qr.merchantCity() == null ? "HARARE" : qr.merchantCity(), 15), "MERCHANT_CITY_REQUIRED")));
        if (qr.reference() != null && !qr.reference().isBlank()) {
            p.append(tlv("62", tlv("05", clean(qr.reference(), 25))));
        }
        p.append("6304");
        return p + crc16(p.toString());
    }

    /** True if the payload's trailing CRC matches its content. */
    public static boolean hasValidCrc(String payload) {
        if (payload == null || payload.length() < 8 || !payload.substring(payload.length() - 8, payload.length() - 4).equals("6304")) {
            return false;
        }
        String body = payload.substring(0, payload.length() - 4);
        return crc16(body).equals(payload.substring(payload.length() - 4));
    }

    static String tlv(String id, String value) {
        if (value.length() > 99) {
            throw new IllegalArgumentException("QR_FIELD_TOO_LONG");
        }
        return id + String.format("%02d", value.length()) + value;
    }

    /** CRC-16/CCITT-FALSE: polynomial 0x1021, initial value 0xFFFF, no reflection, no final XOR. */
    static String crc16(String data) {
        int crc = 0xFFFF;
        for (byte b : data.getBytes(StandardCharsets.US_ASCII)) {
            crc ^= (b & 0xFF) << 8;
            for (int i = 0; i < 8; i++) {
                crc = (crc & 0x8000) != 0 ? (crc << 1) ^ 0x1021 : crc << 1;
                crc &= 0xFFFF;
            }
        }
        return String.format("%04X", crc);
    }

    static String numericCurrency(String code) {
        String c = code == null ? "" : code.toUpperCase(Locale.ROOT);
        if ("ZWG".equals(c) || "ZIG".equals(c)) {
            return "924";
        }
        try {
            return String.format("%03d", Currency.getInstance(c).getNumericCode());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("UNSUPPORTED_CURRENCY");
        }
    }

    private static String mcc(String mcc) {
        return mcc != null && mcc.matches("\\d{4}") ? mcc : "5999";
    }

    /** Strips accents and characters outside the EMVCo common set, and truncates. */
    static String clean(String value, int max) {
        if (value == null) {
            return "";
        }
        String ascii = Normalizer.normalize(value, Normalizer.Form.NFD).replaceAll("\\p{M}", "")
                .replaceAll("[^A-Za-z0-9 .,'&()/-]", "").trim().replaceAll("\\s+", " ");
        return ascii.length() > max ? ascii.substring(0, max).trim() : ascii;
    }

    private static String required(String value, String code) {
        if (value.isBlank()) {
            throw new IllegalArgumentException(code);
        }
        return value;
    }
}
