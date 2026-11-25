package folki.dev.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class MoneyFormatTest {
    @ParameterizedTest
    @CsvSource({
        "63000, '63,000.0'",
        "8300.00, '8,300.0'",
        "-500, -500.0",
        "0, 0.0",
        "1234.5, '1,234.5'",
        "99.99, 99.99",
        "1000000, '1,000,000.0'"
    })
    void formatsLikeInTaskExample(String amount, String expected) {
        assertEquals(expected, MoneyFormat.format(new BigDecimal(amount)));
    }

    @ParameterizedTest
    @CsvSource({"300, true, +300.0", "300, false, -300.0"})
    void signedShowsDirection(String amount, boolean income, String expected) {
        assertEquals(expected, MoneyFormat.signed(new BigDecimal(amount), income));
    }
}
