package folki.dev.core.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.InsufficientFundsError;
import folki.dev.core.exceptions.UserNotFoundError;
import folki.dev.core.exceptions.ValidationError;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class WalletServiceTest {
    private static final Clock CLOCK = Clock.fixed(Instant.parse("2026-11-20T12:00:00Z"), ZoneOffset.UTC);

    private final List<String> notifications = new ArrayList<>();
    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final InMemoryWalletRepository wallets = new InMemoryWalletRepository();
    private WalletService service;
    private Wallet alice;

    @BeforeEach
    void setUp() {
        AuthService auth = new AuthService(users, new PlainPasswordHasher(), 4);
        auth.register("alice", "1234");
        auth.register("bob", "1234");
        AlertService alerts = new AlertService(notifications::add, new StatisticsService(80));
        service = new WalletService(wallets, users, alerts, notifications::add, CLOCK);
        alice = service.open(new User("alice", "", ""));
    }

    private static BigDecimal money(String value) {
        return new BigDecimal(value);
    }

    @Test
    void walletIsBoundToUser() {
        assertEquals("alice", alice.owner());
        assertSame(alice, service.open(new User("alice", "", "")));
    }

    @Test
    void addsIncomeAndExpense() {
        Operation income = service.addIncome(alice, money("20000"), "Зарплата", "аванс", null);
        Operation expense = service.addExpense(alice, money("300"), "Еда", null, null);

        assertEquals(OperationType.INCOME, income.type());
        assertEquals("аванс", income.description());
        assertEquals(LocalDateTime.of(2026, 11, 20, 12, 0), income.dateTime());
        assertEquals(OperationType.EXPENSE, expense.type());
        assertEquals(money("19700.00"), alice.balance());
        assertEquals(2, alice.operations().size());
    }

    @Test
    void newCategoryIsCreatedWithNotification() {
        service.addExpense(alice, money("300"), "  Коммунальные   услуги ", null, null);
        service.addExpense(alice, money("300"), "коммунальные услуги", null, null);

        assertEquals(List.of("Коммунальные услуги"), alice.categories());
        assertEquals(
                1,
                notifications.stream()
                        .filter(n -> n.equals("Создана новая категория «Коммунальные услуги»"))
                        .count());
    }

    @Test
    void validatesCategoryAmountAndDate() {
        assertThrows(ValidationError.class, () -> service.addExpense(alice, money("100"), " ", null, null));
        assertThrows(ValidationError.class, () -> service.addExpense(alice, money("100"), "Еда,Такси", null, null));
        assertThrows(ValidationError.class, () -> service.addExpense(alice, money("-1"), "Еда", null, null));
        assertThrows(ValidationError.class, () -> service.addExpense(alice, money("0"), "Еда", null, null));
        assertThrows(
                ValidationError.class,
                () -> service.addExpense(alice, money("100"), "Еда", null, LocalDate.of(2026, 11, 21)));
        assertThrows(
                ValidationError.class, () -> service.addExpense(alice, money("100"), "Еда", "x".repeat(101), null));
        assertTrue(alice.operations().isEmpty());
    }

    @Test
    void operationCanBeBackdated() {
        Operation op = service.addIncome(alice, money("100"), "Бонус", null, LocalDate.of(2026, 10, 1));

        assertEquals(LocalDate.of(2026, 10, 1), op.dateTime().toLocalDate());
    }

    @Test
    void transferCreatesExpenseForSenderAndIncomeForReceiver() {
        service.addIncome(alice, money("5000"), "Зарплата", null, null);
        int savesBefore = wallets.saves;

        Operation outgoing = service.transfer(alice, "BOB", money("1500"), "за билеты");

        Wallet bob = wallets.load("bob");
        Operation incoming = bob.operations().getFirst();
        assertEquals(OperationType.EXPENSE, outgoing.type());
        assertEquals("bob", outgoing.counterparty());
        assertEquals(WalletService.TRANSFER_CATEGORY, outgoing.category());
        assertEquals(OperationType.INCOME, incoming.type());
        assertEquals("alice", incoming.counterparty());
        assertEquals("за билеты", incoming.description());
        assertEquals(money("3500.00"), alice.balance());
        assertEquals(money("1500.00"), bob.balance());
        assertEquals(savesBefore + 2, wallets.saves);
    }

    @Test
    void transferValidation() {
        service.addIncome(alice, money("100"), "Зарплата", null, null);

        assertThrows(ValidationError.class, () -> service.transfer(alice, "alice", money("10"), null));
        assertThrows(UserNotFoundError.class, () -> service.transfer(alice, "nobody", money("10"), null));
        assertThrows(InsufficientFundsError.class, () -> service.transfer(alice, "bob", money("100.01"), null));
        assertThrows(ValidationError.class, () -> service.transfer(alice, "bob", money("0"), null));
        assertEquals(1, alice.operations().size());
        assertTrue(wallets.load("bob").operations().isEmpty());
    }

    @Test
    void transferWithoutDescriptionKeepsCounterparty() {
        service.addIncome(alice, money("100"), "Зарплата", null, null);

        Operation op = service.transfer(alice, "bob", money("100"), null);

        assertEquals("", op.description());
        assertEquals("bob", op.counterparty());
        assertNull(alice.operations().getFirst().counterparty());
    }
}
