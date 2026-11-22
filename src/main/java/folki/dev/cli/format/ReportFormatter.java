package folki.dev.cli.format;

import folki.dev.core.MoneyFormat;
import folki.dev.core.reports.BudgetLevel;
import folki.dev.core.reports.BudgetStatus;
import folki.dev.core.reports.FinanceSummary;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.NonNull;

/** Текстовое представление отчётов: одинаковое для терминала и для файла. */
public final class ReportFormatter {
    private static final String INDENT = "  ";

    private ReportFormatter() {}

    public static @NonNull String summary(@NonNull FinanceSummary summary) {
        StringBuilder out = new StringBuilder();
        out.append("Период: ").append(summary.filter().describePeriod()).append('\n');
        if (!summary.categories().isEmpty()) {
            out.append("Категории: ")
                    .append(String.join(", ", summary.categories()))
                    .append('\n');
        }
        out.append('\n');

        out.append("Общий доход: ")
                .append(MoneyFormat.format(summary.totalIncome()))
                .append('\n');
        appendByCategory(out, "Доходы по категориям:", summary.incomeByCategory());
        out.append("Общие расходы: ")
                .append(MoneyFormat.format(summary.totalExpense()))
                .append('\n');
        appendByCategory(out, "Расходы по категориям:", summary.expenseByCategory());

        out.append("Бюджет по категориям:\n");
        if (summary.budgets().isEmpty()) {
            out.append(INDENT).append("бюджеты не установлены\n");
        } else {
            out.append(budgets(summary.budgets())).append('\n');
        }
        out.append('\n');
        out.append("Доходы минус расходы: ").append(MoneyFormat.format(summary.balance()));
        return out.toString();
    }

    public static @NonNull String budgets(@NonNull List<BudgetStatus> budgets) {
        TextTable table =
                new TextTable("Категория", "Бюджет", "Потрачено", "Оставшийся бюджет", "Статус").alignRight(1, 2, 3);
        for (BudgetStatus status : budgets) {
            table.addRow(
                    status.category(),
                    MoneyFormat.format(status.limit()),
                    MoneyFormat.format(status.spent()),
                    MoneyFormat.format(status.remaining()),
                    describe(status));
        }
        return table.render(INDENT);
    }

    public static @NonNull String describe(@NonNull BudgetStatus status) {
        return switch (status.level()) {
            case OK, WARNING -> status.level().title + ", " + status.usagePercent() + "%";
            case REACHED -> BudgetLevel.REACHED.title;
            case EXCEEDED ->
                BudgetLevel.EXCEEDED.title + " на "
                        + MoneyFormat.format(status.remaining().negate());
        };
    }

    private static void appendByCategory(
            @NonNull StringBuilder out, @NonNull String title, @NonNull Map<String, BigDecimal> sums) {
        out.append(title).append('\n');
        if (sums.isEmpty()) {
            out.append(INDENT).append("нет операций\n");
            return;
        }
        TextTable table = new TextTable("Категория", "Сумма").alignRight(1);
        sums.forEach((category, amount) -> table.addRow(category, MoneyFormat.format(amount)));
        out.append(table.render(INDENT)).append('\n');
    }
}
