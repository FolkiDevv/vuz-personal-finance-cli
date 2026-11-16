package folki.dev.core.entities;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Одна операция кошелька: доход или расход. Сумма всегда положительная, направление задаёт {@link OperationType}.
 * {@code counterparty} заполнен только у переводов — это логин второго участника.
 */
public record Operation(
        long id,
        OperationType type,
        BigDecimal amount,
        String category,
        String description,
        LocalDateTime dateTime,
        @Nullable String counterparty) {

    public boolean isIncome() {
        return type == OperationType.INCOME;
    }

    public boolean isExpense() {
        return type == OperationType.EXPENSE;
    }

    public @NonNull Operation withCategory(@NonNull String newCategory) {
        return new Operation(id, type, amount, newCategory, description, dateTime, counterparty);
    }

    public @NonNull Operation withId(long newId) {
        return new Operation(newId, type, amount, category, description, dateTime, counterparty);
    }
}
