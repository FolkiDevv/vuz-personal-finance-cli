package folki.dev.cli;

import folki.dev.cli.format.OperationsTable;
import folki.dev.cli.format.ReportFormatter;
import folki.dev.core.Interaction;
import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.ReportWriter;
import folki.dev.core.reports.FinanceSummary;
import folki.dev.core.reports.OperationFilter;
import folki.dev.core.services.AlertService;
import folki.dev.core.services.StatisticsService;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Команды stats, history и alerts. Отчёты выводятся в терминал или в файл (--out). */
public final class ReportCommands {
    static final String STATS_USAGE =
            "stats [--from ГГГГ-ММ-ДД] [--to ГГГГ-ММ-ДД] [--categories \"Еда,Такси\"] [--out файл]";
    static final String HISTORY_USAGE = "history [--from ГГГГ-ММ-ДД] [--to ГГГГ-ММ-ДД] [--categories \"Еда,Такси\"]"
            + " [--type income|expense] [--out файл]";
    private static final Set<String> STATS_OPTIONS = Set.of("from", "to", "categories", "out");
    private static final Set<String> HISTORY_OPTIONS = Set.of("from", "to", "categories", "type", "out");

    private final Interaction intr;
    private final Session session;
    private final StatisticsService statistics;
    private final ReportWriter reportWriter;
    private final AlertService alerts;

    public ReportCommands(
            Interaction intr,
            Session session,
            StatisticsService statistics,
            ReportWriter reportWriter,
            AlertService alerts) {
        this.intr = intr;
        this.session = session;
        this.statistics = statistics;
        this.reportWriter = reportWriter;
        this.alerts = alerts;
    }

    void stats(@NonNull Command command) {
        command.allowOnly(STATS_OPTIONS, STATS_USAGE);
        command.expectArgs(0, 0, STATS_USAGE);
        OperationFilter filter = filterFrom(command);
        FinanceSummary summary = statistics.summarize(session.wallet(), filter);

        warnMissing(summary.missingCategories());
        if (summary.operationsCount() == 0) {
            intr.print("Нет операций за выбранный период и категории, суммы ниже нулевые");
        }
        output(command, "Статистика", ReportFormatter.summary(summary));
    }

    void history(@NonNull Command command) {
        command.allowOnly(HISTORY_OPTIONS, HISTORY_USAGE);
        command.expectArgs(0, 0, HISTORY_USAGE);
        OperationFilter filter = filterFrom(command);
        Wallet wallet = session.wallet();

        warnMissing(statistics.missingCategories(wallet, filter));
        List<Operation> operations = statistics.history(wallet, filter, typeOption(command));
        if (operations.isEmpty()) {
            intr.print(
                    wallet.operations().isEmpty()
                            ? "Операций пока нет. Пример: " + OperationCommands.INCOME_USAGE
                            : "Нет операций, подходящих под условия");
            return;
        }
        output(command, "История операций", OperationsTable.render(operations, "  "));
    }

    void alerts() {
        List<String> warnings = alerts.currentWarnings(session.wallet());
        if (warnings.isEmpty()) {
            intr.print("Предупреждений нет: бюджеты в норме, расходы не превышают доходы");
            return;
        }
        warnings.forEach(warning -> intr.print("[!] " + warning));
    }

    private @NonNull OperationFilter filterFrom(@NonNull Command command) {
        return new OperationFilter(
                command.dateOption("from"), command.dateOption("to"), command.listOption("categories"));
    }

    private static @Nullable OperationType typeOption(@NonNull Command command) {
        String type = command.option("type");
        if (type == null) {
            return null;
        }
        return switch (type.toLowerCase(Locale.ROOT)) {
            case "income", "доход", "доходы" -> OperationType.INCOME;
            case "expense", "расход", "расходы" -> OperationType.EXPENSE;
            default -> throw new ValidationError("Некорректный --type: " + type + ". Допустимо: income или expense");
        };
    }

    private void warnMissing(@NonNull List<String> missing) {
        for (String category : missing) {
            intr.print("[!] Категория «" + category + "» не найдена и не учтена");
        }
    }

    private void output(@NonNull Command command, @NonNull String title, @NonNull String text) {
        String out = command.option("out");
        if (out == null) {
            intr.print(text);
            return;
        }
        Path file;
        try {
            file = Path.of(out);
        } catch (InvalidPathException e) {
            throw new ValidationError("Некорректный путь к файлу: " + out);
        }
        String header = title + " — пользователь " + session.user().login + ", сформировано "
                + LocalDateTime.now(ZoneId.systemDefault()).format(OperationsTable.DATE_TIME) + "\n\n";
        reportWriter.write(file, header + text);
        intr.print("Отчёт сохранён в " + file.toAbsolutePath());
    }
}
