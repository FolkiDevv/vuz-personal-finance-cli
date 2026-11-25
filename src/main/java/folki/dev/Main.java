package folki.dev;

import folki.dev.cli.CliApp;
import folki.dev.cli.CliInteraction;
import folki.dev.core.Interaction;
import folki.dev.core.exceptions.AppException;
import folki.dev.infra.LoggingConfig;
import folki.dev.infra.config.Config;
import folki.dev.infra.config.FinanceSettings;
import folki.dev.infra.config.PropertiesConfig;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;

public class Main {
    static void main() {
        LoggingConfig.configure(LoggingConfig.DEFAULT_RESOURCE);

        Config config = PropertiesConfig.load(PropertiesConfig.DEFAULT_RESOURCE, Path.of("config.properties"));
        FinanceSettings settings = FinanceSettings.fromConfig(config);

        Interaction intr = new CliInteraction();
        CliApp app;
        try {
            app = Application.create(settings, intr, Clock.system(ZoneId.systemDefault()));
        } catch (AppException e) {
            intr.printError(e.getMessage());
            return;
        }
        // Ctrl+C тоже сохраняет кошелёк: при обычном выходе сессия уже закрыта и хук ничего не делает
        Runtime.getRuntime().addShutdownHook(new Thread(app::saveSession, "save-on-exit"));
        app.mainCycle();
    }
}
