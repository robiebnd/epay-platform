package zw.epay.core.config;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.math.BigDecimal;

/**
 * JSON representation of decimal amounts.
 *
 * <p>Clients on API version {@link ApiVersion#STRING_AMOUNTS} or later receive amounts as decimal
 * strings ({@code "125.50"}), so no JavaScript or JSON parser can turn them into binary floating
 * point. Older clients receive plain JSON numbers (never scientific notation) until they upgrade.
 * Requests may send amounts as either strings or numbers; both are parsed exactly as BigDecimal.
 */
@Configuration
public class MoneyJsonConfig {

    @Bean
    SimpleModule decimalAmountModule() {
        SimpleModule module = new SimpleModule("epay-decimal-amounts");
        module.addSerializer(BigDecimal.class, new VersionedDecimalSerializer());
        return module;
    }

    static final class VersionedDecimalSerializer extends StdSerializer<BigDecimal> {
        VersionedDecimalSerializer() {
            super(BigDecimal.class);
        }

        @Override
        public void serialize(BigDecimal value, JsonGenerator gen, SerializerProvider provider) throws IOException {
            String plain = value.toPlainString();
            if (ApiVersion.atLeast(ApiVersion.STRING_AMOUNTS)) {
                gen.writeString(plain);
            } else {
                gen.writeNumber(plain);
            }
        }
    }
}
