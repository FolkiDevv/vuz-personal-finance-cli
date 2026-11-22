package folki.dev.core.services;

import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.CategoryNotFoundError;
import folki.dev.core.reports.BudgetLevel;
import folki.dev.core.reports.BudgetStatus;
import folki.dev.core.reports.FinanceSummary;
import folki.dev.core.reports.OperationFilter;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Подсчёты по кошельку: итоги, суммы по категориям, состояние бюджетов. Кошелёк не меняет. */
public final class StatisticsService {
    private static final Comparator<Operation> CHRONOLOGICAL =
            Comparator.comparing(Operation::dateTime).thenComparing(Operation::id);

    private final int warningPercent;

    public StatisticsService(int warningPercent) {
        this.warningPercent = warningPercent;
    }

    private record Selection(List<String> found, List<String> missing, List<Operation> operations) {}

    public @NonNull FinanceSummary summarize(@NonNull Wallet wallet, @NonNull OperationFilter filter) {
        Selection selection = select(wallet, filter);
        List<Operation> operations = selection.operations();

        Map<String, BigDecimal> income = sumByCategory(operations, OperationType.INCOME);
        Map<String, BigDecimal> expense = sumByCategory(operations, OperationType.EXPENSE);

        Set<String> selectedKeys = selection.found().stream().map(Wallet::key).collect(Collectors.toSet());
        List<BudgetStatus> budgets = new ArrayList<>();
        wallet.budgets().forEach((category, limit) -> {
            if (selectedKeys.isEmpty() || selectedKeys.contains(Wallet.key(category))) {
                budgets.add(status(category, limit, expense.getOrDefault(category, BigDecimal.ZERO)));
            }
        });

        return new FinanceSummary(
                filter,
                selection.found(),
                selection.missing(),
                total(income),
                total(expense),
                income,
                expense,
                budgets,
                operations.size());
    }

    /** Операции выборки в хронологическом порядке, при необходимости только одного типа. */
    public @NonNull List<Operation> history(
            @NonNull Wallet wallet, @NonNull OperationFilter filter, @Nullable OperationType type) {
        return select(wallet, filter).operations().stream()
                .filter(op -> type == null || op.type() == type)
                .sorted(CHRONOLOGICAL)
                .toList();
    }

    /** Категории из фильтра, которых нет в кошельке. */
    public @NonNull List<String> missingCategories(@NonNull Wallet wallet, @NonNull OperationFilter filter) {
        return select(wallet, filter).missing();
    }

    /** Состояние всех бюджетов за всё время. */
    public @NonNull List<BudgetStatus> budgetStatuses(@NonNull Wallet wallet) {
        List<BudgetStatus> result = new ArrayList<>();
        wallet.budgets()
                .forEach((category, limit) -> result.add(status(category, limit, wallet.expenseByCategory(category))));
        return result;
    }

    public @NonNull Optional<BudgetStatus> budgetStatus(@NonNull Wallet wallet, @NonNull String category) {
        return wallet.budget(category)
                .map(limit -> status(
                        wallet.findCategory(category).orElse(category), limit, wallet.expenseByCategory(category)));
    }

    public @NonNull BudgetStatus status(
            @NonNull String category, @NonNull BigDecimal limit, @NonNull BigDecimal spent) {
        return new BudgetStatus(category, limit, spent, BudgetLevel.of(spent, limit, warningPercent));
    }

    private @NonNull Selection select(@NonNull Wallet wallet, @NonNull OperationFilter filter) {
        List<String> found = new ArrayList<>();
        List<String> missing = new ArrayList<>();
        for (String raw : filter.categories()) {
            String name = CategoryNames.normalize(raw);
            wallet.findCategory(name).ifPresentOrElse(found::add, () -> missing.add(name));
        }
        if (filter.hasCategories() && found.isEmpty()) {
            throw new CategoryNotFoundError("Ни одна из категорий не найдена: " + String.join(", ", missing)
                    + ". Список категорий: categories");
        }

        Set<String> keys = found.stream().map(Wallet::key).collect(Collectors.toSet());
        List<Operation> operations = wallet.operations().stream()
                .filter(op -> filter.inPeriod(op.dateTime()))
                .filter(op -> keys.isEmpty() || keys.contains(Wallet.key(op.category())))
                .toList();
        return new Selection(List.copyOf(found), List.copyOf(missing), operations);
    }

    /** Суммы по категориям, от большей к меньшей. */
    private static @NonNull Map<String, BigDecimal> sumByCategory(
            @NonNull List<Operation> operations, @NonNull OperationType type) {
        Map<String, BigDecimal> sums = new HashMap<>();
        for (Operation op : operations) {
            if (op.type() == type) {
                sums.merge(op.category(), op.amount(), BigDecimal::add);
            }
        }
        Map<String, BigDecimal> sorted = new LinkedHashMap<>();
        sums.entrySet().stream()
                .sorted(Map.Entry.<String, BigDecimal>comparingByValue()
                        .reversed()
                        .thenComparing(Map.Entry.comparingByKey()))
                .forEach(entry -> sorted.put(entry.getKey(), entry.getValue()));
        return sorted;
    }

    private static @NonNull BigDecimal total(@NonNull Map<String, BigDecimal> sums) {
        return sums.values().stream().reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
