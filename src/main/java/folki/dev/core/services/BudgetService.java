package folki.dev.core.services;

import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.CategoryNotFoundError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.Notifier;
import java.math.BigDecimal;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Управление категориями и бюджетами кошелька. */
public final class BudgetService {
    private static final Logger LOG = Logger.getLogger(BudgetService.class.getName());

    private final AlertService alerts;
    private final Notifier notifier;

    public BudgetService(AlertService alerts, Notifier notifier) {
        this.alerts = alerts;
        this.notifier = notifier;
    }

    public @NonNull String addCategory(@NonNull Wallet wallet, @NonNull String rawName) {
        String name = CategoryNames.normalize(rawName);
        wallet.findCategory(name).ifPresent(existing -> {
            throw new ValidationError("Категория «" + existing + "» уже существует");
        });
        return wallet.addCategory(name);
    }

    /**
     * Переименовывает категорию. Операции и бюджет переезжают вместе с ней.
     *
     * @return прежнее название категории
     */
    public @NonNull String renameCategory(@NonNull Wallet wallet, @NonNull String rawOld, @NonNull String rawNew) {
        String oldName = requireCategory(wallet, rawOld);
        String newName = CategoryNames.normalize(rawNew);
        if (oldName.equals(newName)) {
            throw new ValidationError("Новое название совпадает со старым: " + oldName);
        }
        boolean sameKey = Wallet.key(oldName).equals(Wallet.key(newName));
        if (!sameKey && wallet.hasCategory(newName)) {
            throw new ValidationError("Категория «" + newName + "» уже существует, выберите другое название");
        }
        wallet.renameCategory(oldName, newName);
        LOG.info("Кошелёк " + wallet.owner() + ": категория " + oldName + " переименована в " + newName);
        return oldName;
    }

    public @NonNull String deleteCategory(@NonNull Wallet wallet, @NonNull String rawName) {
        String name = requireCategory(wallet, rawName);
        long operations = wallet.countOperations(name);
        if (operations > 0) {
            throw new ValidationError("В категории «" + name + "» есть операции (" + operations
                    + "), удалить её нельзя. Её можно переименовать: category rename");
        }
        wallet.removeCategory(name);
        LOG.info("Кошелёк " + wallet.owner() + ": удалена категория " + name);
        return name;
    }

    /**
     * Устанавливает или меняет бюджет категории. Если категории нет, она создаётся.
     *
     * @return прежний бюджет или {@code null}, если его не было
     */
    public @Nullable BigDecimal setBudget(
            @NonNull Wallet wallet, @NonNull String rawCategory, @NonNull BigDecimal limit) {
        String name = CategoryNames.normalize(rawCategory);
        BigDecimal value = Amounts.validate(limit);
        boolean newCategory = !wallet.hasCategory(name);
        BigDecimal previous = wallet.budget(name).orElse(null);

        wallet.setBudget(name, value);
        if (newCategory) {
            notifier.notify("Создана новая категория «" + name + "»");
        }
        LOG.info("Кошелёк " + wallet.owner() + ": бюджет " + name + " = " + value + " (был " + previous + ")");
        alerts.afterBudgetChange(wallet, name);
        return previous;
    }

    /** Удаляет бюджет категории и возвращает удалённый лимит. */
    public @NonNull BigDecimal removeBudget(@NonNull Wallet wallet, @NonNull String rawCategory) {
        String name = requireCategory(wallet, rawCategory);
        BigDecimal limit = wallet.budget(name)
                .orElseThrow(() -> new ValidationError("Для категории «" + name + "» бюджет не установлен"));
        wallet.removeBudget(name);
        LOG.info("Кошелёк " + wallet.owner() + ": удалён бюджет категории " + name);
        return limit;
    }

    public @NonNull String requireCategory(@NonNull Wallet wallet, @NonNull String rawName) {
        String name = CategoryNames.normalize(rawName);
        return wallet.findCategory(name)
                .orElseThrow(() ->
                        new CategoryNotFoundError("Категория «" + name + "» не найдена. Список категорий: categories"));
    }
}
