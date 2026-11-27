package folki.dev;

import folki.dev.cli.CliApp;
import folki.dev.cli.CliInteraction;
import folki.dev.core.Interaction;
import folki.dev.core.exceptions.AppException;
import folki.dev.infra.LoggingConfig;
import folki.dev.infra.config.Config;
import folki.dev.infra.config.FinanceSettings;
import folki.dev.infra.config.PropertiesConfig;
import folki.dev.infra.console.WindowsConsole;
import java.nio.file.Path;
import java.time.Clock;
import java.time.ZoneId;
import org.jspecify.annotations.Nullable;

public class Main {
    static void main() {
        LoggingConfig.configure(LoggingConfig.DEFAULT_RESOURCE);

        Config config = PropertiesConfig.load(PropertiesConfig.DEFAULT_RESOURCE, Path.of("config.properties"));
        FinanceSettings settings = FinanceSettings.fromConfig(config);

        Integer originalCodePage = WindowsConsole.switchToUtf8();
        Interaction intr = new CliInteraction(originalCodePage != null);
        CliApp app;
        try {
            app = Application.create(settings, intr, Clock.system(ZoneId.systemDefault()));
        } catch (AppException e) {
            intr.printError(e.getMessage());
            restoreCodePage(originalCodePage);
            System.exit(1);
            return;
        }
        // Ctrl+C тоже сохраняет кошелёк: при обычном выходе сессия уже закрыта и хук только возвращает кодировку
        CliApp running = app;
        Runtime.getRuntime()
                .addShutdownHook(new Thread(
                        () -> {
                            running.saveSession();
                            restoreCodePage(originalCodePage);
                        },
                        "save-on-exit"));
        running.mainCycle();
    }

    private static void restoreCodePage(@Nullable Integer codePage) {
        if (codePage != null) {
            WindowsConsole.setCodePage(codePage);
        }
    }
}
