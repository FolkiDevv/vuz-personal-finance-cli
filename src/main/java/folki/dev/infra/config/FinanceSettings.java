package folki.dev.infra.config;

import java.nio.file.Path;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;

public record FinanceSettings(
        Path storageDir, int budgetWarningPercent, int passwordMinLength, int hashIterations) {

    private static final Logger LOG = Logger.getLogger(FinanceSettings.class.getName());

    public static final String DEFAULT_STORAGE_DIR = "data";
    public static final int DEFAULT_BUDGET_WARNING_PERCENT = 80;
    public static final int DEFAULT_PASSWORD_MIN_LENGTH = 4;
    public static final int DEFAULT_HASH_ITERATIONS = 120_000;
    private static final int MAX_WARNING_PERCENT = 99;

    public static @NonNull FinanceSettings fromConfig(@NonNull Config config) {
        int warningPercent =
                config.getPositiveInt("alerts.budgetWarningPercent", DEFAULT_BUDGET_WARNING_PERCENT);
        if (warningPercent > MAX_WARNING_PERCENT) {
            LOG.warning("Значение alerts.budgetWarningPercent должно быть от 1 до " + MAX_WARNING_PERCENT
                    + ", используется " + DEFAULT_BUDGET_WARNING_PERCENT);
            warningPercent = DEFAULT_BUDGET_WARNING_PERCENT;
        }
        return new FinanceSettings(
                Path.of(config.getOptional("storage.dir").orElse(DEFAULT_STORAGE_DIR)),
                warningPercent,
                config.getPositiveInt("security.passwordMinLength", DEFAULT_PASSWORD_MIN_LENGTH),
                config.getPositiveInt("security.hashIterations", DEFAULT_HASH_ITERATIONS));
    }

    public @NonNull Path usersFile() {
        return storageDir.resolve("users.json");
    }

    public @NonNull Path walletsDir() {
        return storageDir.resolve("wallets");
    }
}
