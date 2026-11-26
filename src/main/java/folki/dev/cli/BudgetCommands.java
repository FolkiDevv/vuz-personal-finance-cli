package folki.dev.cli;

import folki.dev.cli.format.ReportFormatter;
import folki.dev.cli.format.TextTable;
import folki.dev.core.Interaction;
import folki.dev.core.MoneyFormat;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.reports.BudgetStatus;
import folki.dev.core.services.Amounts;
import folki.dev.core.services.BudgetService;
import folki.dev.core.services.CategoryNames;
import folki.dev.core.services.StatisticsService;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NonNull;

/** Команды category и budget. */
public final class BudgetCommands {
    static final String CATEGORY_USAGE = "category add|rename|delete|list ...";
    static final String CATEGORY_ADD_USAGE = "category add <название>";
    static final String CATEGORY_RENAME_USAGE = "category rename \"<старое название>\" \"<новое название>\"";
    static final String CATEGORY_DELETE_USAGE = "category delete <название>";
    static final String BUDGET_USAGE = "budget set|delete|list ...";
    static final String BUDGET_SET_USAGE = "budget set <категория> <сумма>";
    static final String BUDGET_DELETE_USAGE = "budget delete <категория>";

    private final Interaction intr;
    private final Session session;
    private final BudgetService budgetService;
    private final StatisticsService statistics;

    public BudgetCommands(
            Interaction intr, Session session, BudgetService budgetService, StatisticsService statistics) {
        this.intr = intr;
        this.session = session;
        this.budgetService = budgetService;
        this.statistics = statistics;
    }

    void category(@NonNull Command command) {
        command.allowOnly(Set.of(), CATEGORY_USAGE);
        String action = command.requireArg(0, CATEGORY_USAGE);
        Wallet wallet = session.wallet();
        switch (action) {
            case "add" -> {
                String name = budgetService.addCategory(wallet, command.joinArgs(1, CATEGORY_ADD_USAGE));
                intr.print("Категория «" + name + "» создана");
            }
            case "rename" -> {
                command.expectArgs(3, 3, CATEGORY_RENAME_USAGE);
                String newName = command.requireArg(2, CATEGORY_RENAME_USAGE);
                String oldName =
                        budgetService.renameCategory(wallet, command.requireArg(1, CATEGORY_RENAME_USAGE), newName);
                intr.print("Категория «" + oldName + "» переименована в «"
                        + wallet.findCategory(newName).orElse(newName) + "», операций перенесено: "
                        + wallet.countOperations(newName));
            }
            case "delete" -> {
                String category = command.joinArgs(1, CATEGORY_DELETE_USAGE);
                boolean hadBudget =
                        wallet.budget(CategoryNames.normalize(category)).isPresent();
                String name = budgetService.deleteCategory(wallet, category);
                intr.print("Категория «" + name + "» удалена" + (hadBudget ? " вместе с её бюджетом" : ""));
            }
            case "list" -> categories();
            default ->
                throw new ValidationError("Неизвестное действие «" + action + "». Использование: " + CATEGORY_USAGE);
        }
    }

    void categories() {
        Wallet wallet = session.wallet();
        List<String> categories = wallet.categories();
        if (categories.isEmpty()) {
            intr.print("Категорий пока нет. Пример: " + CATEGORY_ADD_USAGE);
            return;
        }
        TextTable table = new TextTable("Категория", "Операций", "Доходы", "Расходы", "Бюджет").alignRight(1, 2, 3, 4);
        for (String category : categories) {
            table.addRow(
                    category,
                    String.valueOf(wallet.countOperations(category)),
                    MoneyFormat.format(wallet.incomeByCategory(category)),
                    MoneyFormat.format(wallet.expenseByCategory(category)),
                    wallet.budget(category).map(MoneyFormat::format).orElse("—"));
        }
        intr.print(table.render("  "));
    }

    void budget(@NonNull Command command) {
        command.allowOnly(Set.of(), BUDGET_USAGE);
        String action = command.requireArg(0, BUDGET_USAGE);
        Wallet wallet = session.wallet();
        switch (action) {
            case "set" -> {
                command.expectArgs(3, Integer.MAX_VALUE, BUDGET_SET_USAGE);
                int amountIndex = command.args().size() - 1;
                BigDecimal limit = Amounts.parse(command.requireArg(amountIndex, BUDGET_SET_USAGE));
                String category = String.join(" ", command.args().subList(1, amountIndex));
                BigDecimal previous = budgetService.setBudget(wallet, category, limit);
                String name = wallet.findCategory(category).orElse(category);
                intr.print(
                        previous == null
                                ? "Бюджет «" + name + "» установлен: " + MoneyFormat.format(limit)
                                : "Бюджет «" + name + "» изменён: " + MoneyFormat.format(previous) + " → "
                                        + MoneyFormat.format(limit));
            }
            case "delete" -> {
                String category = command.joinArgs(1, BUDGET_DELETE_USAGE);
                BigDecimal removed = budgetService.removeBudget(wallet, category);
                intr.print("Бюджет «" + wallet.findCategory(category).orElse(category) + "» ("
                        + MoneyFormat.format(removed) + ") удалён");
            }
            case "list" -> budgets();
            default ->
                throw new ValidationError("Неизвестное действие «" + action + "». Использование: " + BUDGET_USAGE);
        }
    }

    void budgets() {
        List<BudgetStatus> budgets = statistics.budgetStatuses(session.wallet());
        if (budgets.isEmpty()) {
            intr.print("Бюджеты не установлены. Пример: " + BUDGET_SET_USAGE);
            return;
        }
        intr.print(ReportFormatter.budgets(budgets));
    }
}
