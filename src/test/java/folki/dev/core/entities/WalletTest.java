package folki.dev.core.entities;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WalletTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 11, 20, 12, 0);

    private final Wallet wallet = new Wallet("alice");

    private Operation add(OperationType type, String amount, String category) {
        return wallet.addOperation(type, new BigDecimal(amount), category, "", NOW, null);
    }

    @Test
    void balanceIsIncomeMinusExpenses() {
        add(OperationType.INCOME, "1000", "Зарплата");
        add(OperationType.EXPENSE, "300", "Еда");
        add(OperationType.EXPENSE, "150.50", "Такси");

        assertEquals(new BigDecimal("1000"), wallet.totalIncome());
        assertEquals(new BigDecimal("450.50"), wallet.totalExpense());
        assertEquals(new BigDecimal("549.50"), wallet.balance());
    }

    @Test
    void categoriesAreCaseInsensitiveAndKeepFirstSpelling() {
        add(OperationType.EXPENSE, "300", "Еда");
        Operation second = add(OperationType.EXPENSE, "500", "ЕДА");

        assertEquals(List.of("Еда"), wallet.categories());
        assertEquals("Еда", second.category());
        assertEquals(new BigDecimal("800"), wallet.expenseByCategory("еда"));
    }

    @Test
    void operationIdsAreSequential() {
        assertEquals(1, add(OperationType.INCOME, "1", "A").id());
        assertEquals(2, add(OperationType.INCOME, "1", "A").id());
    }

    @Test
    void renameMovesOperationsAndBudget() {
        add(OperationType.EXPENSE, "3000", "Коммунальные услуги");
        wallet.setBudget("Коммунальные услуги", new BigDecimal("2500"));

        wallet.renameCategory("коммунальные услуги", "ЖКХ");

        assertEquals(List.of("ЖКХ"), wallet.categories());
        assertEquals("ЖКХ", wallet.operations().getFirst().category());
        assertEquals(Map.of("ЖКХ", new BigDecimal("2500")), wallet.budgets());
        assertFalse(wallet.hasCategory("Коммунальные услуги"));
    }

    @Test
    void restoreKeepsIdsAndContinuesNumbering() {
        wallet.restoreOperation(new Operation(7, OperationType.INCOME, BigDecimal.TEN, "Бонус", "", NOW, null));

        assertTrue(wallet.hasCategory("бонус"));
        assertEquals(8, add(OperationType.INCOME, "1", "Бонус").id());
    }
}
