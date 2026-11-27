package folki.dev.core.reports;

import java.math.BigDecimal;
import java.math.RoundingMode;
import org.jspecify.annotations.NonNull;

/** Состояние бюджета категории: лимит, сколько потрачено и что осталось (может быть отрицательным). */
public record BudgetStatus(String category, BigDecimal limit, BigDecimal spent, BudgetLevel level) {
    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public @NonNull BigDecimal remaining() {
        return limit.subtract(spent);
    }

    /** Процент использования бюджета, округлённый вниз. */
    public int usagePercent() {
        return spent.multiply(HUNDRED).divide(limit, 0, RoundingMode.DOWN).intValue();
    }
}
