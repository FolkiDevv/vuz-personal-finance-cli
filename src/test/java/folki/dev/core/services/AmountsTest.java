package folki.dev.core.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import folki.dev.core.exceptions.ValidationError;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class AmountsTest {
    @ParameterizedTest
    @CsvSource({"1500, 1500.00", "99.9, 99.90", "99.90, 99.90", "'99,90', 99.90", "0.01, 0.01", " 300 , 300.00"})
    void parsesValidAmounts(String raw, String expected) {
        assertEquals(new BigDecimal(expected), Amounts.parse(raw));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "   ", "abc", "-5", "0", "0.00", "1.234", "1e5", "12.", ".5", "1 000", "1000000000.01"})
    void rejectsInvalidAmounts(String raw) {
        assertThrows(ValidationError.class, () -> Amounts.parse(raw));
    }

    @Test
    void acceptsMaximumAndRejectsHugeNumbers() {
        assertEquals(new BigDecimal("1000000000.00"), Amounts.parse("1000000000"));
        assertThrows(ValidationError.class, () -> Amounts.parse("99999999999999999999"));
    }

    @Test
    void validateChecksScaleOfBigDecimal() {
        assertThrows(ValidationError.class, () -> Amounts.validate(new BigDecimal("1.001")));
        assertEquals(new BigDecimal("1.00"), Amounts.validate(new BigDecimal("1.000")));
    }
}
