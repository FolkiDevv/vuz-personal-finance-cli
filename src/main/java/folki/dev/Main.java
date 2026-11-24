package folki.dev;

import folki.dev.cli.AuthCommands;
import folki.dev.cli.BudgetCommands;
import folki.dev.cli.CliApp;
import folki.dev.cli.CliCommands;
import folki.dev.cli.CliInteraction;
import folki.dev.cli.ExchangeCommands;
import folki.dev.cli.OperationCommands;
import folki.dev.cli.ReportCommands;
import folki.dev.cli.Session;
import folki.dev.cli.SoutNotifier;
import folki.dev.core.Interaction;
import folki.dev.core.exceptions.AppException;
import folki.dev.core.ports.UserRepository;
import folki.dev.core.services.AlertService;
import folki.dev.core.services.AuthService;
import folki.dev.core.services.BudgetService;
import folki.dev.core.services.ExchangeService;
import folki.dev.core.services.StatisticsService;
import folki.dev.core.services.WalletService;
import folki.dev.infra.LoggingConfig;
import folki.dev.infra.config.Config;
import folki.dev.infra.config.FinanceSettings;
import folki.dev.infra.config.PropertiesConfig;
import folki.dev.infra.exchange.CsvWalletFormat;
import folki.dev.infra.exchange.JsonWalletFormat;
import folki.dev.infra.report.TextFileReportWriter;
import folki.dev.infra.security.Pbkdf2PasswordHasher;
import folki.dev.infra.storage.JsonUserRepository;
import folki.dev.infra.storage.JsonWalletRepository;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import java.util.List;

public class Main {
    static void main() {
        LoggingConfig.configure(LoggingConfig.DEFAULT_RESOURCE);

        Config config = PropertiesConfig.load(PropertiesConfig.DEFAULT_RESOURCE, Path.of("config.properties"));
        FinanceSettings settings = FinanceSettings.fromConfig(config);

        Interaction intr = new CliInteraction();
        UserRepository users;
        try {
            users = JsonUserRepository.load(settings.usersFile());
        } catch (AppException e) {
            intr.printError(e.getMessage());
            return;
        }

        SoutNotifier notifier = new SoutNotifier(intr);
        Clock clock = Clock.system(ZoneId.systemDefault());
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
        CliApp app = new CliApp(intr, session, notifier, commands);
        Runtime.getRuntime().addShutdownHook(new Thread(app::saveSession, "save-on-exit"));
        app.mainCycle();
    }
}
