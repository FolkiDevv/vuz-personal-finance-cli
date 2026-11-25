package folki.dev.core.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class AlertServiceTest {
    private final List<String> notifications = new ArrayList<>();
    private AlertService alerts;
    private WalletService wallets;
    private Wallet wallet;

    @BeforeEach
    void setUp() {
        alerts = new AlertService(notifications::add, new StatisticsService(80));
        wallets = new WalletService(
                new InMemoryWalletRepository(),
                new InMemoryUserRepository(),
                alerts,
                message -> {},
                Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC));
        wallet = wallets.open(new User("alice", "", ""));
        wallets.addIncome(wallet, new BigDecimal("10000"), "Зарплата", null, null);
        wallet.setBudget("Еда", new BigDecimal("1000"));
    }

    private void spend(String amount, String category) {
        wallets.addExpense(wallet, new BigDecimal(amount), category, null, null);
    }

    @Test
    void warnsOnceWhenCrossingWarningThreshold() {
        spend("700", "Еда");
        assertTrue(notifications.isEmpty());

        spend("100", "Еда");
        spend("50", "Еда");

        assertEquals(List.of("Израсходовано 80% бюджета «Еда»: осталось 200.0 из 1,000.0"), notifications);
    }

    @Test
    void notifiesWhenLimitReachedAndThenOnEveryExceedingExpense() {
        spend("1000", "Еда");
        spend("50", "Еда");
        spend("10", "Еда");

        assertEquals(3, notifications.size());
        assertEquals("Бюджет «Еда» исчерпан: потрачено 1,000.0 из 1,000.0", notifications.get(0));
        assertEquals("Превышен бюджет «Еда»: потрачено 1,050.0 из 1,000.0, перерасход 50.0", notifications.get(1));
        assertTrue(notifications.get(2).contains("перерасход 60.0"));
    }

    @Test
    void categoryWithoutBudgetDoesNotWarn() {
        spend("5000", "Кино");

        assertTrue(notifications.isEmpty());
    }

    @Test
    void notifiesWhenExpensesExceedIncomeAndOnZeroBalance() {
        spend("9000", "Кино");
        spend("1000", "Кино");
        assertEquals(List.of("Баланс кошелька равен нулю"), notifications);

        spend("1", "Кино");
        spend("1", "Кино");

        assertEquals(2, notifications.size());
        assertEquals("Расходы превысили доходы: расходы 10,001.0, доходы 10,000.0, разница 1.0", notifications.get(1));
    }

    @Test
    void currentWarningsSummarizeWallet() {
        assertTrue(alerts.currentWarnings(wallet).isEmpty());

        spend("900", "Еда");
        spend("9500", "Кино");

        List<String> warnings = alerts.currentWarnings(wallet);
        assertEquals(2, warnings.size());
        assertTrue(warnings.get(0).startsWith("Израсходовано 90% бюджета «Еда»"));
        assertTrue(warnings.get(1).startsWith("Расходы превысили доходы"));
    }
}
