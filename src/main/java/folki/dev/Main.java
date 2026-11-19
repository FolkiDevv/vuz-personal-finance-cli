package folki.dev;

import folki.dev.cli.AuthCommands;
import folki.dev.cli.CliApp;
import folki.dev.cli.CliInteraction;
import folki.dev.cli.Session;
import folki.dev.core.Interaction;
import folki.dev.core.exceptions.AppException;
import folki.dev.core.ports.UserRepository;
import folki.dev.core.services.AuthService;
import folki.dev.core.services.WalletService;
import folki.dev.infra.LoggingConfig;
import folki.dev.infra.config.Config;
import folki.dev.infra.config.FinanceSettings;
import folki.dev.infra.config.PropertiesConfig;
import folki.dev.infra.security.Pbkdf2PasswordHasher;
import folki.dev.infra.storage.JsonUserRepository;
import folki.dev.infra.storage.JsonWalletRepository;
import java.nio.file.Path;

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

        AuthService authService = new AuthService(
                users, new Pbkdf2PasswordHasher(settings.hashIterations()), settings.passwordMinLength());
        WalletService walletService = new WalletService(new JsonWalletRepository(settings.walletsDir()));

        Session session = new Session(walletService);
        CliApp app = new CliApp(intr, session, new AuthCommands(intr, session, authService));
        Runtime.getRuntime().addShutdownHook(new Thread(app::saveSession, "save-on-exit"));
        app.mainCycle();
    }
}
