package folki.dev.core.services;

import folki.dev.core.MoneyFormat;
import folki.dev.core.entities.Operation;
import folki.dev.core.entities.Wallet;
import folki.dev.core.ports.Notifier;
import folki.dev.core.reports.BudgetLevel;
import folki.dev.core.reports.BudgetStatus;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;

/**
 * Оповещения о состоянии кошелька. Об уровне бюджета («близко к лимиту», «исчерпан») сообщаем один раз — в момент,
 * когда расход его пересёк. О превышении бюджета — при каждом новом расходе в категории, пока бюджет превышен.
 */
public final class AlertService {
    private static final Logger LOG = Logger.getLogger(AlertService.class.getName());

    private final Notifier notifier;
    private final StatisticsService statistics;

    public AlertService(Notifier notifier, StatisticsService statistics) {
        this.notifier = notifier;
        this.statistics = statistics;
    }

    /** Проверки после нового расхода: бюджет его категории, расходы против доходов, нулевой баланс. */
    public void afterExpense(@NonNull Wallet wallet, @NonNull Operation expense) {
        statistics.budgetStatus(wallet, expense.category()).ifPresent(after -> {
            BudgetStatus before = statistics.status(
                    after.category(), after.limit(), after.spent().subtract(expense.amount()));
            notifyBudget(before.level(), after);
        });

        BigDecimal income = wallet.totalIncome();
        BigDecimal expenses = wallet.totalExpense();
        BigDecimal expensesBefore = expenses.subtract(expense.amount());
        if (expenses.compareTo(income) > 0 && expensesBefore.compareTo(income) <= 0) {
            send(overspendingMessage(income, expenses));
        }
        if (wallet.balance().signum() == 0) {
            send("Баланс кошелька равен нулю");
        }
    }

    /** После установки или изменения бюджета: сразу сообщаем, если новый лимит уже почти исчерпан или превышен. */
    public void afterBudgetChange(@NonNull Wallet wallet, @NonNull String category) {
        statistics.budgetStatus(wallet, category).ifPresent(status -> notifyBudget(BudgetLevel.OK, status));
    }

    /** Все актуальные предупреждения по кошельку: показываются при входе и по команде alerts. */
    public @NonNull List<String> currentWarnings(@NonNull Wallet wallet) {
        List<String> warnings = new ArrayList<>();
        for (BudgetStatus status : statistics.budgetStatuses(wallet)) {
            if (status.level() != BudgetLevel.OK) {
                warnings.add(budgetMessage(status));
            }
        }
        BigDecimal income = wallet.totalIncome();
        BigDecimal expenses = wallet.totalExpense();
        if (expenses.compareTo(income) > 0) {
            warnings.add(overspendingMessage(income, expenses));
        } else if (!wallet.operations().isEmpty() && wallet.balance().signum() == 0) {
            warnings.add("Баланс кошелька равен нулю");
        }
        return warnings;
    }

    private void notifyBudget(@NonNull BudgetLevel before, @NonNull BudgetStatus after) {
        boolean crossed = after.level().isWorseThan(before);
        if (after.level() == BudgetLevel.EXCEEDED || (crossed && after.level() != BudgetLevel.OK)) {
            send(budgetMessage(after));
        }
    }

    private static @NonNull String budgetMessage(@NonNull BudgetStatus status) {
        String category = "«" + status.category() + "»";
        return switch (status.level()) {
            case EXCEEDED ->
                "Превышен бюджет " + category + ": потрачено " + MoneyFormat.format(status.spent()) + " из "
                        + MoneyFormat.format(status.limit()) + ", перерасход "
                        + MoneyFormat.format(status.remaining().negate());
            case REACHED ->
                "Бюджет " + category + " исчерпан: потрачено " + MoneyFormat.format(status.spent()) + " из "
                        + MoneyFormat.format(status.limit());
            case WARNING ->
                "Израсходовано " + status.usagePercent() + "% бюджета " + category + ": осталось "
                        + MoneyFormat.format(status.remaining()) + " из " + MoneyFormat.format(status.limit());
            case OK -> "Бюджет " + category + " в норме";
        };
    }

    private static @NonNull String overspendingMessage(@NonNull BigDecimal income, @NonNull BigDecimal expenses) {
        return "Расходы превысили доходы: расходы " + MoneyFormat.format(expenses) + ", доходы "
                + MoneyFormat.format(income) + ", разница " + MoneyFormat.format(expenses.subtract(income));
    }

    private void send(@NonNull String message) {
        LOG.info("Оповещение: " + message);
        notifier.notify(message);
    }
}
