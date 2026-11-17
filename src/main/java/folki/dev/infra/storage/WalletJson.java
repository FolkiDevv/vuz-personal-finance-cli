package folki.dev.infra.storage;

import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Представление кошелька в JSON. Используется и для файлов кошельков, и для экспорта снимка кошелька. Поля могут
 * прийти пустыми из повреждённого или написанного вручную файла, поэтому {@link #toWallet()} всё проверяет.
 */
public record WalletJson(
        int version,
        String owner,
        List<String> categories,
        Map<String, BigDecimal> budgets,
        List<OperationJson> operations) {

    public static final int CURRENT_VERSION = 1;

    public record OperationJson(
            long id,
            String type,
            BigDecimal amount,
            String category,
            String description,
            String dateTime,
            @Nullable String counterparty) {}

    public static @NonNull WalletJson fromWallet(@NonNull Wallet wallet) {
        List<OperationJson> operations = wallet.operations().stream()
                .map(op -> new OperationJson(
                        op.id(),
                        op.type().name(),
                        op.amount(),
                        op.category(),
                        op.description(),
                        op.dateTime().toString(),
                        op.counterparty()))
                .toList();
        return new WalletJson(CURRENT_VERSION, wallet.owner(), wallet.categories(), wallet.budgets(), operations);
    }

    /**
     * Собирает кошелёк из JSON.
     *
     * @throws IllegalArgumentException если данные неполные или некорректные
     */
    public @NonNull Wallet toWallet() {
        Wallet wallet = new Wallet(require(owner, "owner"));
        for (String category : Objects.requireNonNullElse(categories, List.<String>of())) {
            wallet.addCategory(require(category, "categories[]"));
        }
        for (OperationJson json : Objects.requireNonNullElse(operations, List.<OperationJson>of())) {
            wallet.restoreOperation(toOperation(require(json, "operations[]")));
        }
        Objects.requireNonNullElse(budgets, Map.<String, BigDecimal>of())
                .forEach((category, limit) -> wallet.setBudget(category, requirePositive(limit, "budgets")));
        return wallet;
    }

    private static @NonNull Operation toOperation(@NonNull OperationJson json) {
        if (json.id() <= 0) {
            throw new IllegalArgumentException("некорректный id операции: " + json.id());
        }
        return new Operation(
                json.id(),
                OperationType.valueOf(require(json.type(), "type")),
                requirePositive(json.amount(), "amount"),
                require(json.category(), "category"),
                Objects.requireNonNullElse(json.description(), ""),
                LocalDateTime.parse(require(json.dateTime(), "dateTime")),
                json.counterparty());
    }

    private static <T> @NonNull T require(@Nullable T value, @NonNull String field) {
        if (value == null || (value instanceof String s && s.isBlank())) {
            throw new IllegalArgumentException("не заполнено поле " + field);
        }
        return value;
    }

    private static @NonNull BigDecimal requirePositive(@Nullable BigDecimal value, @NonNull String field) {
        BigDecimal amount = require(value, field);
        if (amount.signum() <= 0) {
            throw new IllegalArgumentException("сумма в поле " + field + " должна быть больше нуля: " + amount);
        }
        return amount;
    }
}
