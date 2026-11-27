package folki.dev.cli;

import folki.dev.core.Interaction;
import folki.dev.core.entities.Wallet;
import folki.dev.core.services.AlertService;
import folki.dev.core.services.ExchangeService;
import java.nio.file.Path;
import java.util.Set;
import org.jspecify.annotations.NonNull;

/** Команды export и import. */
public final class ExchangeCommands {
    static final String EXPORT_USAGE = "export <файл.csv|файл.json>";
    static final String IMPORT_USAGE = "import <файл.csv|файл.json>";

    private final Interaction intr;
    private final Session session;
    private final ExchangeService exchange;
    private final AlertService alerts;

    public ExchangeCommands(Interaction intr, Session session, ExchangeService exchange, AlertService alerts) {
        this.intr = intr;
        this.session = session;
        this.exchange = exchange;
        this.alerts = alerts;
    }

    void exportWallet(@NonNull Command command) {
        command.allowOnly(Set.of(), EXPORT_USAGE);
        command.expectArgs(1, 1, EXPORT_USAGE);
        Path file = command.pathArg(0, EXPORT_USAGE);
        Wallet wallet = session.wallet();

        String contents = exchange.export(wallet, file);
        intr.print("Экспортировано в " + file.toAbsolutePath() + " (" + contents + "), операций: "
                + wallet.operations().size());
    }

    void importWallet(@NonNull Command command) {
        command.allowOnly(Set.of(), IMPORT_USAGE);
        command.expectArgs(1, 1, IMPORT_USAGE);
        Path file = command.pathArg(0, IMPORT_USAGE);
        Wallet wallet = session.wallet();

        ExchangeService.ImportResult result = exchange.importInto(wallet, file);
        intr.print("Импорт из " + file.getFileName() + ": добавлено операций " + result.added()
                + ", пропущено повторов " + result.skipped() + ", бюджетов " + result.budgets());
        if (result.added() > 0 || result.budgets() > 0) {
            alerts.currentWarnings(wallet).forEach(warning -> intr.print(SoutNotifier.PREFIX + warning));
        }
    }
}
