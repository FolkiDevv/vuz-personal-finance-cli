package folki.dev.core.services;

import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.Notifier;
import folki.dev.core.ports.WalletRepository;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class WalletService {
    private static final Logger LOG = Logger.getLogger(WalletService.class.getName());
    public static final LocalDate MIN_DATE = LocalDate.of(2000, 1, 1);

    private final WalletRepository wallets;
    private final AlertService alerts;
    private final Notifier notifier;
    private final Clock clock;

    public WalletService(WalletRepository wallets, AlertService alerts, Notifier notifier, Clock clock) {
        this.wallets = wallets;
        this.alerts = alerts;
        this.notifier = notifier;
        this.clock = clock;
    }

    public @NonNull Wallet open(@NonNull User user) {
        return wallets.load(user.login);
    }

    public void save(@NonNull Wallet wallet) {
        wallets.save(wallet);
    }

    public @NonNull Operation addIncome(
            @NonNull Wallet wallet,
            @NonNull BigDecimal amount,
            @NonNull String category,
            @Nullable String description,
            @Nullable LocalDate date) {
        return add(wallet, OperationType.INCOME, amount, category, description, date);
    }

    public @NonNull Operation addExpense(
            @NonNull Wallet wallet,
            @NonNull BigDecimal amount,
            @NonNull String category,
            @Nullable String description,
            @Nullable LocalDate date) {
        Operation operation = add(wallet, OperationType.EXPENSE, amount, category, description, date);
        alerts.afterExpense(wallet, operation);
        return operation;
    }

    private @NonNull Operation add(
            @NonNull Wallet wallet,
            @NonNull OperationType type,
            @NonNull BigDecimal amount,
            @NonNull String category,
            @Nullable String description,
            @Nullable LocalDate date) {
        BigDecimal value = Amounts.validate(amount);
        String name = CategoryNames.normalize(category);
        String text = description == null ? "" : CategoryNames.description(description);
        LocalDateTime dateTime = resolveDateTime(date);

        boolean newCategory = !wallet.hasCategory(name);
        Operation operation = wallet.addOperation(type, value, name, text, dateTime, null);
        if (newCategory) {
            notifier.notify("Создана новая категория «" + operation.category() + "»");
        }
        LOG.info(
                "Кошелёк " + wallet.owner() + ": " + type.title + " " + value + " в категории " + operation.category());
        return operation;
    }

    private @NonNull LocalDateTime resolveDateTime(@Nullable LocalDate date) {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
        if (date == null) {
            return now;
        }
        if (date.isAfter(now.toLocalDate())) {
            throw new ValidationError("Дата операции не может быть в будущем: " + date);
        }
        if (date.isBefore(MIN_DATE)) {
            throw new ValidationError("Слишком ранняя дата операции: " + date + ", минимум " + MIN_DATE);
        }
        return date.atTime(now.toLocalTime());
    }
}
