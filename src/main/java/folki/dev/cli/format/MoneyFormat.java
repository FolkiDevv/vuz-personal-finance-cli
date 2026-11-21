package folki.dev.cli.format;

import java.math.BigDecimal;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import org.jspecify.annotations.NonNull;

/** Формат сумм как в задании: разделитель тысяч — запятая, минимум один знак после точки ({@code 63,000.0}). */
public final class MoneyFormat {
    private static final String PATTERN = "#,##0.0#";

    private MoneyFormat() {}

    public static @NonNull String format(@NonNull BigDecimal amount) {
        // DecimalFormat не потокобезопасен, поэтому создаём на каждый вызов
        return new DecimalFormat(PATTERN, DecimalFormatSymbols.getInstance(Locale.US)).format(amount);
    }

    public static @NonNull String signed(@NonNull BigDecimal amount, boolean income) {
        return (income ? "+" : "-") + format(amount);
    }
}
