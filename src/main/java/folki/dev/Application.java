package folki.dev;

import folki.dev.cli.AuthCommands;
import folki.dev.cli.BudgetCommands;
import folki.dev.cli.CliApp;
import folki.dev.cli.CliCommands;
import folki.dev.cli.ExchangeCommands;
import folki.dev.cli.OperationCommands;
import folki.dev.cli.ReportCommands;
import folki.dev.cli.Session;
import folki.dev.cli.SoutNotifier;
import folki.dev.core.Interaction;
import folki.dev.core.exceptions.FailToLoadStorageError;
import folki.dev.core.ports.UserRepository;
import folki.dev.core.services.AlertService;
import folki.dev.core.services.AuthService;
import folki.dev.core.services.BudgetService;
import folki.dev.core.services.ExchangeService;
import folki.dev.core.services.StatisticsService;
import folki.dev.core.services.WalletService;
import folki.dev.infra.config.FinanceSettings;
import folki.dev.infra.exchange.CsvWalletFormat;
import folki.dev.infra.exchange.JsonWalletFormat;
import folki.dev.infra.report.TextFileReportWriter;
import folki.dev.infra.security.Pbkdf2PasswordHasher;
import folki.dev.infra.storage.JsonUserRepository;
import folki.dev.infra.storage.JsonWalletRepository;
import java.time.Clock;
import java.util.List;
import org.jspecify.annotations.NonNull;

/** Сборка всех зависимостей приложения. Используется в {@link Main} и в интеграционных тестах. */
public final class Application {
    private Application() {}

    public static @NonNull CliApp create(
            @NonNull FinanceSettings settings, @NonNull Interaction intr, @NonNull Clock clock)
            throws FailToLoadStorageError {
        UserRepository users = JsonUserRepository.load(settings.usersFile());

        SoutNotifier notifier = new SoutNotifier(intr);
        StatisticsService statistics = new StatisticsService(settings.budgetWarningPercent());
        AlertService alerts = new AlertService(notifier, statistics);
        AuthService authService = new AuthService(
                users, new Pbkdf2PasswordHasher(settings.hashIterations()), settings.passwordMinLength());
        WalletService walletService =
                new WalletService(new JsonWalletRepository(settings.walletsDir()), users, alerts, notifier, clock);
        BudgetService budgetService = new BudgetService(alerts, notifier);
        ExchangeService exchange = new ExchangeService(List.of(new CsvWalletFormat(), new JsonWalletFormat()));

        Session session = new Session(walletService);
        CliCommands commands = new CliCommands(
                new AuthCommands(intr, session, authService, alerts),
                new OperationCommands(intr, session, walletService),
                new BudgetCommands(intr, session, budgetService, statistics),
                new ReportCommands(intr, session, statistics, new TextFileReportWriter(), alerts),
                new ExchangeCommands(intr, session, exchange, alerts));
        return new CliApp(intr, session, notifier, commands);
    }
}
