package folki.dev.infra.config;

import static org.junit.jupiter.api.Assertions.assertEquals;

import folki.dev.TempDirs;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FinanceSettingsTest {
    private Path tempDir;

    @BeforeEach
    void createDir() throws Exception {
        tempDir = TempDirs.create();
    }

    @AfterEach
    void deleteDir() throws Exception {
        TempDirs.delete(tempDir);
    }

    @Test
    void readsBundledConfig() {
        FinanceSettings settings = FinanceSettings.fromConfig(
                PropertiesConfig.load(PropertiesConfig.DEFAULT_RESOURCE, tempDir.resolve("absent.properties")));

        assertEquals(Path.of("data"), settings.storageDir());
        assertEquals(80, settings.budgetWarningPercent());
        assertEquals(Path.of("data", "wallets"), settings.walletsDir());
    }

    @Test
    void externalFileOverridesBundledValues() throws Exception {
        Path external = tempDir.resolve("config.properties");
        Files.writeString(external, "alerts.budgetWarningPercent=90\nstorage.dir=other\n");

        FinanceSettings settings =
                FinanceSettings.fromConfig(PropertiesConfig.load(PropertiesConfig.DEFAULT_RESOURCE, external));

        assertEquals(90, settings.budgetWarningPercent());
        assertEquals(Path.of("other", "users.json"), settings.usersFile());
    }

    @Test
    void invalidValuesFallBackToDefaults() {
        Config config = new PropertiesConfig()
                .loadConfig(Map.of(
                        "alerts.budgetWarningPercent", "150",
                        "security.passwordMinLength", "abc",
                        "security.hashIterations", "-1"));

        FinanceSettings settings = FinanceSettings.fromConfig(config);

        assertEquals(FinanceSettings.DEFAULT_BUDGET_WARNING_PERCENT, settings.budgetWarningPercent());
        assertEquals(FinanceSettings.DEFAULT_PASSWORD_MIN_LENGTH, settings.passwordMinLength());
        assertEquals(FinanceSettings.DEFAULT_HASH_ITERATIONS, settings.hashIterations());
        assertEquals(Path.of(FinanceSettings.DEFAULT_STORAGE_DIR), settings.storageDir());
    }
}
