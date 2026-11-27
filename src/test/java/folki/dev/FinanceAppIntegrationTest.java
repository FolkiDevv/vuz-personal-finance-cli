package folki.dev;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.infra.config.FinanceSettings;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.regex.Pattern;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Сценарии целиком: настоящие сервисы, JSON-хранилище во временной папке, ввод из списка строк. */
class FinanceAppIntegrationTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC);
    private static final Pattern BUDGET_ROW = Pattern.compile("Еда +500\\.0 +0\\.0 +500\\.0 +в норме, 0%");

    private Path tempDir;

    @BeforeEach
    void createDir() throws Exception {
        tempDir = TempDirs.create();
    }

    @AfterEach
    void deleteDir() throws Exception {
        TempDirs.delete(tempDir);
    }

    private String run(String... lines) {
        FinanceSettings settings = new FinanceSettings(tempDir.resolve("data"), 80, 4, 1_000);
        ScriptedInteraction intr = new ScriptedInteraction(lines);
        Application.create(settings, intr, CLOCK).mainCycle();
        return intr.output();
    }

    @Test
    void taskExampleFromRegistrationToReport() {
        String output = run(
                "register alice",
                "secret",
                "secret",
                "expense 300 Еда",
                "expense 500 Еда",
                "expense 3000 Развлечения",
                "expense 3000 Коммунальные услуги",
                "expense 1500 Такси",
                "income 20000 Зарплата",
                "income 40000 Зарплата",
                "income 3000 Бонус",
                "budget set Еда 4000",
                "budget set Развлечения 3000",
                "budget set Коммунальные услуги 2500",
                "stats",
                "exit");

        assertTrue(output.contains("Общий доход: 63,000.0"), output);
        assertTrue(output.contains("Зарплата   60,000.0"), output);
        assertTrue(output.contains("Общие расходы: 8,300.0"), output);
        assertTrue(output.contains("Коммунальные услуги  2,500.0    3,000.0             -500.0"), output);
        assertTrue(output.contains("Еда                  4,000.0      800.0            3,200.0"), output);
        assertTrue(output.contains("Развлечения          3,000.0    3,000.0                0.0"), output);
        assertTrue(output.contains("[!] Превышен бюджет «Коммунальные услуги»"), output);
        assertTrue(output.contains("Данные кошелька сохранены."), output);
    }

    @Test
    void walletIsSavedOnExitAndLoadedOnLogin() {
        run("register alice", "secret", "secret", "income 1000 Зарплата", "budget set Еда 500", "exit");
        assertTrue(Files.exists(tempDir.resolve("data").resolve("wallets").resolve("alice.json")));

        String output = run("login alice", "secret", "balance", "budgets", "exit");

        assertTrue(output.contains("Добро пожаловать, alice! Баланс: 1,000.0, операций в кошельке: 1"), output);
        assertTrue(BUDGET_ROW.matcher(output).find(), output);
    }

    @Test
    void endOfInputAlsoSavesWallet() {
        run("register alice", "secret", "secret", "income 1000 Зарплата");

        String output = run("login alice", "secret", "exit");

        assertTrue(output.contains("Баланс: 1,000.0"), output);
    }

    @Test
    void usersAreIsolatedAndPasswordIsChecked() {
        run(
                "register alice",
                "secret",
                "secret",
                "income 1000 Зарплата",
                "logout",
                "register bob",
                "qwerty",
                "qwerty",
                "balance",
                "exit");

        String output = run("login alice", "wrong", "balance", "login bob", "qwerty", "balance", "exit");

        assertTrue(output.contains("ОШИБКА: Неверный логин или пароль"), output);
        assertTrue(output.contains("ОШИБКА: Сначала войдите"), output);
        assertTrue(output.contains("Баланс: 0.0"), output);
    }

    @Test
    void transferReachesReceiverWalletFile() {
        run("register bob", "qwerty", "qwerty", "exit");
        String sender = run(
                "register alice",
                "secret",
                "secret",
                "income 5000 Зарплата",
                "transfer bob 1500 --desc билеты",
                "exit");

        String receiver = run("login bob", "qwerty", "history", "exit");

        assertTrue(sender.contains("Перевод №2 выполнен: 1,500.0 → bob. Баланс: 3,500.0"), sender);
        assertTrue(receiver.contains("Баланс: 1,500.0"), receiver);
        assertTrue(receiver.contains("билеты (от alice)"), receiver);
    }

    @Test
    void invalidInputDoesNotCrashTheLoop() {
        String output = run(
                "foo",
                "income 100 Зарплата",
                "register alice",
                "secret",
                "secret",
                "income abc Зарплата",
                "expense -5 Еда",
                "expense 100",
                "stats --categories Кино",
                "stats --from 2026-02-30",
                "category delete Кино",
                "help",
                "exit");

        assertTrue(output.contains("Неизвестная команда «foo», введите help"), output);
        assertTrue(output.contains("Некорректная сумма: abc"), output);
        assertTrue(output.contains("Сумма должна быть положительной"), output);
        assertTrue(output.contains("Не хватает аргументов. Использование: expense"), output);
        assertTrue(output.contains("Ни одна из категорий не найдена: Кино"), output);
        assertTrue(output.contains("Некорректная дата --from"), output);
        assertTrue(output.contains("Категория «Кино» не найдена"), output);
        assertTrue(output.contains("Экспорт и импорт:"), output);
        assertFalse(output.contains("Внутренняя ошибка"), output);
    }

    @Test
    void reportCanBeWrittenToFile() throws Exception {
        Path report = tempDir.resolve("reports").resolve("stats.txt");

        String output =
                run("register alice", "secret", "secret", "income 1000 Зарплата", "stats --out " + report, "exit");

        assertTrue(output.contains("Отчёт сохранён в"), output);
        String content = Files.readString(report);
        assertTrue(content.startsWith("Статистика — пользователь alice"), content);
        assertTrue(content.contains("Общий доход: 1,000.0"), content);
    }
}
