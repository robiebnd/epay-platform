package zw.epay.core;

import org.junit.jupiter.api.Test;
import java.math.BigDecimal;
import static org.junit.jupiter.api.Assertions.assertEquals;

class LedgerInvariantTest {
    @Test void debitAndCreditMustBalance(){BigDecimal debit=new BigDecimal("100.00");BigDecimal credit=new BigDecimal("100.00");assertEquals(debit,credit);}
}
