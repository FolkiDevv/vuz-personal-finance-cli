package folki.dev.core.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.CategoryNotFoundError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.reports.BudgetLevel;
import folki.dev.core.reports.BudgetStatus;
import folki.dev.core.reports.FinanceSummary;
import folki.dev.core.reports.OperationFilter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Данные из примера в задании. */
class StatisticsServiceTest {
    private final StatisticsService statistics = new StatisticsService(80);
    private final Wallet wallet = new Wallet("alice");

    private void add(OperationType type, String amount, String category, LocalDate date) {
        wallet.addOperation(type, new BigDecimal(amount), category, "", date.atTime(12, 0), null);
    }

    @BeforeEach
    void setUp() {
        LocalDate october = LocalDate.of(2026, 10, 15);
        LocalDate november = LocalDate.of(2026, 11, 15);
        add(OperationType.EXPENSE, "300", "Еда", october);
        add(OperationType.EXPENSE, "500", "Еда", november);
        add(OperationType.EXPENSE, "3000", "Развлечения", november);
        add(OperationType.EXPENSE, "3000", "Коммунальные услуги", november);
        add(OperationType.EXPENSE, "1500", "Такси", november);
        add(OperationType.INCOME, "20000", "Зарплата", october);
        add(OperationType.INCOME, "40000", "Зарплата", november);
        add(OperationType.INCOME, "3000", "Бонус", november);
        wallet.setBudget("Еда", new BigDecimal("4000"));
        wallet.setBudget("Развлечения", new BigDecimal("3000"));
        wallet.setBudget("Коммунальные услуги", new BigDecimal("2500"));
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    private static BudgetStatus budget(FinanceSummary summary, String category) {
        return summary.budgets().stream()
                .filter(status -> status.category().equals(category))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void summaryMatchesTaskExample() {
        FinanceSummary summary = statistics.summarize(wallet, OperationFilter.all());

        assertEquals(0, money("63000").compareTo(summary.totalIncome()));
        assertEquals(0, money("8300").compareTo(summary.totalExpense()));
        assertEquals(0, money("60000").compareTo(summary.incomeByCategory().get("Зарплата")));
        assertEquals(
                0,
                money("-500").compareTo(budget(summary, "Коммунальные услуги").remaining()));
        assertEquals(0, money("3200").compareTo(budget(summary, "Еда").remaining()));
        assertEquals(0, money("0").compareTo(budget(summary, "Развлечения").remaining()));
        assertEquals(8, summary.operationsCount());
    }

    @Test
    void budgetLevels() {
        FinanceSummary summary = statistics.summarize(wallet, OperationFilter.all());

        assertEquals(
                BudgetLevel.EXCEEDED, budget(summary, "Коммунальные услуги").level());
        assertEquals(BudgetLevel.OK, budget(summary, "Еда").level());
        assertEquals(20, budget(summary, "Еда").usagePercent());
        assertEquals(BudgetLevel.REACHED, budget(summary, "Развлечения").level());
    }

    @Test
    void categoriesAreSortedByAmount() {
        FinanceSummary summary = statistics.summarize(wallet, OperationFilter.all());

        assertEquals(
                List.of("Коммунальные услуги", "Развлечения", "Такси", "Еда"),
                List.copyOf(summary.expenseByCategory().keySet()));
    }

    @Test
    void filtersBySeveralCategoriesAndReportsMissingOnes() {
        OperationFilter filter = new OperationFilter(null, null, List.of("еда", "Такси", "Кино"));

        FinanceSummary summary = statistics.summarize(wallet, filter);

        assertEquals(List.of("Еда", "Такси"), summary.categories());
        assertEquals(List.of("Кино"), summary.missingCategories());
        assertEquals(0, money("2300").compareTo(summary.totalExpense()));
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.totalIncome()));
        assertEquals(1, summary.budgets().size());
    }

    @Test
    void failsWhenNoCategoryFound() {
        OperationFilter filter = new OperationFilter(null, null, List.of("Кино", "Театр"));

        assertThrows(CategoryNotFoundError.class, () -> statistics.summarize(wallet, filter));
    }

    @Test
    void filtersByPeriodIncludingBounds() {
        OperationFilter october = new OperationFilter(LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 15), List.of());

        FinanceSummary summary = statistics.summarize(wallet, october);

        assertEquals(0, money("20000").compareTo(summary.totalIncome()));
        assertEquals(0, money("300").compareTo(summary.totalExpense()));
        assertEquals(Map.of("Еда", money("300")), summary.expenseByCategory());
        assertEquals(0, money("3700").compareTo(budget(summary, "Еда").remaining()));
    }

    @Test
    void emptyPeriodGivesZeroes() {
        OperationFilter future = new OperationFilter(LocalDate.of(2027, 1, 1), null, List.of());

        FinanceSummary summary = statistics.summarize(wallet, future);

        assertEquals(0, summary.operationsCount());
        assertTrue(summary.expenseByCategory().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(summary.balance()));
    }

    @Test
    void invalidPeriodIsRejected() {
        assertThrows(
                ValidationError.class,
                () -> new OperationFilter(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 11, 1), List.of()));
    }

    @Test
    void historyIsChronologicalAndFiltersByType() {
        List<Operation> incomes = statistics.history(wallet, OperationFilter.all(), OperationType.INCOME);
        List<Operation> all = statistics.history(wallet, OperationFilter.all(), null);

        assertEquals(3, incomes.size());
        assertTrue(incomes.stream().allMatch(Operation::isIncome));
        assertEquals(LocalDateTime.of(2026, 10, 15, 12, 0), all.getFirst().dateTime());
        assertEquals(8, all.size());
    }
}
