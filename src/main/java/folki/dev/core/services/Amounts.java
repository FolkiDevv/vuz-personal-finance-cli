package folki.dev.core.services;

import folki.dev.core.exceptions.ValidationError;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;

/** Разбор и проверка денежных сумм. Деньги хранятся в {@link BigDecimal} с двумя знаками после точки. */
public final class Amounts {
    public static final int SCALE = 2;
    public static final BigDecimal MAX_AMOUNT = new BigDecimal("1000000000");
    private static final Pattern AMOUNT = Pattern.compile("\\d{1,13}([.,]\\d{1,2})?");

    private Amounts() {}

    /** Принимает {@code 1500}, {@code 1500.5}, {@code 1500,50}. */
    public static @NonNull BigDecimal parse(@NonNull String raw) {
        String value = raw.strip();
        if (value.isEmpty()) {
            throw new ValidationError("Сумма не может быть пустой");
        }
        if (value.startsWith("-")) {
            throw new ValidationError("Сумма должна быть положительной, получено: " + value);
        }
        if (!AMOUNT.matcher(value).matches()) {
            throw new ValidationError("Некорректная сумма: " + value
                    + ". Нужно число, не больше двух знаков после точки, например 1500 или 99.90");
        }
        return validate(new BigDecimal(value.replace(',', '.')));
    }

    public static @NonNull BigDecimal validate(@NonNull BigDecimal amount) {
        if (amount.signum() <= 0) {
            throw new ValidationError("Сумма должна быть больше нуля");
        }
        if (amount.compareTo(MAX_AMOUNT) > 0) {
            throw new ValidationError(
                    "Слишком большая сумма: " + amount.toPlainString() + ", максимум " + MAX_AMOUNT.toPlainString());
        }
        if (amount.stripTrailingZeros().scale() > SCALE) {
            throw new ValidationError(
                    "У суммы не может быть больше двух знаков после точки: " + amount.toPlainString());
        }
        return amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }
}
