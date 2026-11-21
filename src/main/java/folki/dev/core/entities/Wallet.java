package folki.dev.core.entities;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Кошелёк пользователя: все операции, категории и бюджеты. Баланс не хранится отдельно, а считается по операциям,
 * поэтому не может разойтись с историей.
 *
 * <p>Категории сравниваются без учёта регистра: «Еда» и «еда» — одна категория, показывается то написание, с
 * которым категорию создали.
 */
public final class Wallet {
    private final String owner;
    private final List<Operation> operations = new ArrayList<>();
    private final Map<String, String> categories = new LinkedHashMap<>();
    private final Map<String, BigDecimal> budgets = new LinkedHashMap<>();
    private long nextOperationId = 1;

    public Wallet(String owner) {
        this.owner = owner;
    }

    public static @NonNull String key(@NonNull String category) {
        return category.toLowerCase(Locale.ROOT);
    }

    public @NonNull String owner() {
        return owner;
    }

    public @NonNull List<Operation> operations() {
        return Collections.unmodifiableList(operations);
    }

    public @NonNull Operation addOperation(
            @NonNull OperationType type,
            @NonNull BigDecimal amount,
            @NonNull String category,
            @NonNull String description,
            @NonNull LocalDateTime dateTime,
            @Nullable String counterparty) {
        String name = addCategory(category);
        Operation operation = new Operation(nextOperationId++, type, amount, name, description, dateTime, counterparty);
        operations.add(operation);
        return operation;
    }

    /** Добавляет уже существующую операцию как есть (при загрузке из файла). */
    public void restoreOperation(@NonNull Operation operation) {
        String name = addCategory(operation.category());
        operations.add(operation.withCategory(name));
        nextOperationId = Math.max(nextOperationId, operation.id() + 1);
    }

    public @NonNull Optional<String> findCategory(@NonNull String name) {
        return Optional.ofNullable(categories.get(key(name)));
    }

    public boolean hasCategory(@NonNull String name) {
        return categories.containsKey(key(name));
    }

    /** Добавляет категорию, если её ещё нет, и возвращает её название в кошельке. */
    public @NonNull String addCategory(@NonNull String name) {
        return categories.computeIfAbsent(key(name), k -> name);
    }

    public @NonNull List<String> categories() {
        return List.copyOf(categories.values());
    }

    /** Переименовывает категорию вместе со всеми её операциями и бюджетом. */
    public void renameCategory(@NonNull String oldName, @NonNull String newName) {
        String oldKey = key(oldName);
        String newKey = key(newName);

        Map<String, String> renamed = new LinkedHashMap<>();
        categories.forEach((k, v) -> renamed.put(k.equals(oldKey) ? newKey : k, k.equals(oldKey) ? newName : v));
        categories.clear();
        categories.putAll(renamed);

        BigDecimal budget = budgets.remove(oldKey);
        if (budget != null) {
            budgets.put(newKey, budget);
        }
        operations.replaceAll(op -> key(op.category()).equals(oldKey) ? op.withCategory(newName) : op);
    }

    public void removeCategory(@NonNull String name) {
        categories.remove(key(name));
        budgets.remove(key(name));
    }

    public long countOperations(@NonNull String category) {
        String k = key(category);
        return operations.stream().filter(op -> key(op.category()).equals(k)).count();
    }

    public @NonNull Optional<BigDecimal> budget(@NonNull String category) {
        return Optional.ofNullable(budgets.get(key(category)));
    }

    public void setBudget(@NonNull String category, @NonNull BigDecimal limit) {
        addCategory(category);
        budgets.put(key(category), limit);
    }

    public void removeBudget(@NonNull String category) {
        budgets.remove(key(category));
    }

    /** Бюджеты в виде «название категории → лимит» в порядке добавления. */
    public @NonNull Map<String, BigDecimal> budgets() {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        budgets.forEach((k, limit) -> result.put(categories.getOrDefault(k, k), limit));
        return result;
    }

    public @NonNull BigDecimal totalIncome() {
        return sum(OperationType.INCOME);
    }

    public @NonNull BigDecimal totalExpense() {
        return sum(OperationType.EXPENSE);
    }

    public @NonNull BigDecimal balance() {
        return totalIncome().subtract(totalExpense());
    }

    public @NonNull BigDecimal expenseByCategory(@NonNull String category) {
        return sumByCategory(OperationType.EXPENSE, category);
    }

    public @NonNull BigDecimal incomeByCategory(@NonNull String category) {
        return sumByCategory(OperationType.INCOME, category);
    }

    private @NonNull BigDecimal sumByCategory(@NonNull OperationType type, @NonNull String category) {
        String k = key(category);
        return operations.stream()
                .filter(op -> op.type() == type && key(op.category()).equals(k))
                .map(Operation::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private @NonNull BigDecimal sum(@NonNull OperationType type) {
        return operations.stream()
                .filter(op -> op.type() == type)
                .map(Operation::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public String toString() {
        return "Wallet{" + "owner='" + owner + '\'' + ", operations=" + operations.size() + ", balance=" + balance()
                + '}';
    }
}
