package folki.dev.core.services;

import folki.dev.core.MoneyFormat;
import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.InsufficientFundsError;
import folki.dev.core.exceptions.UserNotFoundError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.Notifier;
import folki.dev.core.ports.UserRepository;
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
    public static final String TRANSFER_CATEGORY = "Переводы";

    private final WalletRepository wallets;
    private final UserRepository users;
    private final AlertService alerts;
    private final Notifier notifier;
    private final Clock clock;

    public WalletService(
            WalletRepository wallets, UserRepository users, AlertService alerts, Notifier notifier, Clock clock) {
        this.wallets = wallets;
        this.users = users;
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

    /**
     * Перевод другому пользователю: у отправителя фиксируется расход, у получателя — доход, оба в категории
     * «Переводы» с логином второй стороны. Кошелёк получателя загружается, если он ещё не в памяти.
     */
    public @NonNull Operation transfer(
            @NonNull Wallet from,
            @NonNull String receiverLogin,
            @NonNull BigDecimal amount,
            @Nullable String description) {
        String receiver = AuthService.normalizeLogin(receiverLogin);
        if (receiver.equals(from.owner())) {
            throw new ValidationError("Нельзя перевести деньги самому себе");
        }
        if (users.findByLogin(receiver) == null) {
            throw new UserNotFoundError("Пользователь «" + receiver + "» не найден");
        }
        BigDecimal value = Amounts.validate(amount);
        if (value.compareTo(from.balance()) > 0) {
            throw new InsufficientFundsError("Недостаточно средств: баланс " + MoneyFormat.format(from.balance())
                    + ", сумма перевода " + MoneyFormat.format(value));
        }
        String text = description == null ? "" : CategoryNames.description(description);
        LocalDateTime now = resolveDateTime(null);

        Wallet to = wallets.load(receiver);
        Operation outgoing = from.addOperation(OperationType.EXPENSE, value, TRANSFER_CATEGORY, text, now, receiver);
        to.addOperation(OperationType.INCOME, value, TRANSFER_CATEGORY, text, now, from.owner());
        // сохраняем оба кошелька сразу: получатель сейчас не в системе, и перевод должен попасть в его файл
        wallets.save(to);
        wallets.save(from);
        LOG.info("Перевод " + value + " от " + from.owner() + " пользователю " + receiver);

        alerts.afterExpense(from, outgoing);
        return outgoing;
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
