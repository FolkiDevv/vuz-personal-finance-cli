package folki.dev.core.reports;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NonNull;

/**
 * Сводка по кошельку за выбранный период и категории.
 *
 * @param categories найденные категории из фильтра (пусто — все категории)
 * @param missingCategories категории из фильтра, которых нет в кошельке
 */
public record FinanceSummary(
        OperationFilter filter,
        List<String> categories,
        List<String> missingCategories,
        BigDecimal totalIncome,
        BigDecimal totalExpense,
        Map<String, BigDecimal> incomeByCategory,
        Map<String, BigDecimal> expenseByCategory,
        List<BudgetStatus> budgets,
        int operationsCount) {

    public @NonNull BigDecimal balance() {
        return totalIncome.subtract(totalExpense);
    }
}
