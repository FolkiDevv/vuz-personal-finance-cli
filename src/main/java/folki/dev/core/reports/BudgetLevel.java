package folki.dev.core.reports;

import java.math.BigDecimal;
import org.jspecify.annotations.NonNull;

/** Насколько израсходован бюджет категории. Порядок констант важен: от лучшего к худшему. */
public enum BudgetLevel {
    OK("в норме"),
    WARNING("близко к лимиту"),
    REACHED("лимит исчерпан"),
    EXCEEDED("превышен");

    public final String title;

    BudgetLevel(String title) {
        this.title = title;
    }

    public static @NonNull BudgetLevel of(@NonNull BigDecimal spent, @NonNull BigDecimal limit, int warningPercent) {
        int cmp = spent.compareTo(limit);
        if (cmp > 0) {
            return EXCEEDED;
        }
        if (cmp == 0) {
            return REACHED;
        }
        BigDecimal threshold =
                limit.multiply(BigDecimal.valueOf(warningPercent)).divide(BigDecimal.valueOf(100));
        return spent.compareTo(threshold) >= 0 ? WARNING : OK;
    }

    public boolean isWorseThan(@NonNull BudgetLevel other) {
        return compareTo(other) > 0;
    }
}
