package folki.dev.cli;

import folki.dev.cli.format.MoneyFormat;
import folki.dev.cli.format.OperationsTable;
import folki.dev.core.Interaction;
import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import folki.dev.core.services.Amounts;
import folki.dev.core.services.WalletService;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NonNull;

/** Команды income, expense, balance, history. */
public final class OperationCommands {
    static final String INCOME_USAGE = "income <сумма> <категория> [--desc описание] [--date ГГГГ-ММ-ДД]";
    static final String EXPENSE_USAGE = "expense <сумма> <категория> [--desc описание] [--date ГГГГ-ММ-ДД]";
    private static final Set<String> OPERATION_OPTIONS = Set.of("desc", "date");

    private final Interaction intr;
    private final Session session;
    private final WalletService walletService;

    public OperationCommands(Interaction intr, Session session, WalletService walletService) {
        this.intr = intr;
        this.session = session;
        this.walletService = walletService;
    }

    void income(@NonNull Command command) {
        add(command, OperationType.INCOME, INCOME_USAGE);
    }

    void expense(@NonNull Command command) {
        add(command, OperationType.EXPENSE, EXPENSE_USAGE);
    }

    private void add(@NonNull Command command, @NonNull OperationType type, @NonNull String usage) {
        command.allowOnly(OPERATION_OPTIONS, usage);
        Wallet wallet = session.wallet();
        BigDecimal amount = Amounts.parse(command.requireArg(0, usage));
        String category = command.joinArgs(1, usage);

        Operation op = type == OperationType.INCOME
                ? walletService.addIncome(wallet, amount, category, command.option("desc"), command.dateOption("date"))
                : walletService.addExpense(
                        wallet, amount, category, command.option("desc"), command.dateOption("date"));
        intr.print("Добавлен " + type.title + " №" + op.id() + ": " + MoneyFormat.format(op.amount()) + " — "
                + op.category() + ". Баланс: " + MoneyFormat.format(wallet.balance()));
    }

    void balance() {
        Wallet wallet = session.wallet();
        intr.print("Баланс: " + MoneyFormat.format(wallet.balance()));
        intr.print("  доходы:  " + MoneyFormat.format(wallet.totalIncome()));
        intr.print("  расходы: " + MoneyFormat.format(wallet.totalExpense()));
    }

    void history() {
        List<Operation> operations = session.wallet().operations().stream()
                .sorted(Comparator.comparing(Operation::dateTime).thenComparing(Operation::id))
                .toList();
        if (operations.isEmpty()) {
            intr.print("Операций пока нет. Пример: " + INCOME_USAGE);
            return;
        }
        intr.print(OperationsTable.render(operations, "  "));
    }
}
