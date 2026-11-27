package folki.dev.core.reports;

import folki.dev.core.exceptions.ValidationError;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Выборка операций: период (границы включительно) и список категорий. Пустой список категорий — все категории.
 */
public record OperationFilter(
        @Nullable LocalDate from, @Nullable LocalDate to, List<String> categories) {
    public OperationFilter {
        if (from != null && to != null && from.isAfter(to)) {
            throw new ValidationError("Начало периода (" + from + ") позже его конца (" + to + ")");
        }
        categories = List.copyOf(categories);
    }

    public static @NonNull OperationFilter all() {
        return new OperationFilter(null, null, List.of());
    }

    public boolean hasCategories() {
        return !categories.isEmpty();
    }

    public boolean hasPeriod() {
        return from != null || to != null;
    }

    public boolean inPeriod(@NonNull LocalDateTime dateTime) {
        LocalDate date = dateTime.toLocalDate();
        return (from == null || !date.isBefore(from)) && (to == null || !date.isAfter(to));
    }

    public @NonNull String describePeriod() {
        if (from != null && to != null) {
            return "с " + from + " по " + to;
        }
        if (from != null) {
            return "с " + from;
        }
        if (to != null) {
            return "по " + to;
        }
        return "всё время";
    }
}
