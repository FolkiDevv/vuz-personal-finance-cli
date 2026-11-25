package folki.dev.core.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.CategoryNotFoundError;
import folki.dev.core.exceptions.ValidationError;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;

class BudgetServiceTest {
    private final List<String> notifications = new ArrayList<>();
    private final BudgetService service =
            new BudgetService(new AlertService(notifications::add, new StatisticsService(80)), notifications::add);
    private final Wallet wallet = new Wallet("alice");

    private void expense(String amount, String category) {
        wallet.addOperation(
                OperationType.EXPENSE,
                new BigDecimal(amount),
                category,
                "",
                LocalDateTime.of(2026, 11, 1, 10, 0),
                null);
    }

    @Test
    void setsAndEditsBudget() {
        assertNull(service.setBudget(wallet, "Еда", new BigDecimal("4000")));
        BigDecimal previous = service.setBudget(wallet, "еда", new BigDecimal("4500"));

        assertEquals(new BigDecimal("4000.00"), previous);
        assertEquals(Optional.of(new BigDecimal("4500.00")), wallet.budget("Еда"));
        assertEquals(List.of("Еда"), wallet.categories());
    }

    @Test
    void budgetForNewCategoryCreatesIt() {
        service.setBudget(wallet, "Развлечения", new BigDecimal("3000"));

        assertTrue(wallet.hasCategory("развлечения"));
        assertTrue(notifications.contains("Создана новая категория «Развлечения»"));
    }

    @Test
    void rejectsInvalidBudget() {
        assertThrows(ValidationError.class, () -> service.setBudget(wallet, "Еда", BigDecimal.ZERO));
        assertThrows(ValidationError.class, () -> service.setBudget(wallet, "Еда", new BigDecimal("-100")));
        assertThrows(ValidationError.class, () -> service.setBudget(wallet, "", new BigDecimal("100")));
        assertTrue(wallet.budgets().isEmpty());
    }

    @Test
    void lowerBudgetThanSpentNotifiesImmediately() {
        expense("3000", "Коммунальные услуги");

        service.setBudget(wallet, "Коммунальные услуги", new BigDecimal("2500"));

        assertEquals(1, notifications.size());
        assertTrue(notifications.getFirst().startsWith("Превышен бюджет «Коммунальные услуги»"));
    }

    @Test
    void removesBudget() {
        service.setBudget(wallet, "Еда", new BigDecimal("4000"));

        assertEquals(new BigDecimal("4000.00"), service.removeBudget(wallet, "ЕДА"));
        assertTrue(wallet.budgets().isEmpty());
        assertThrows(ValidationError.class, () -> service.removeBudget(wallet, "Еда"));
        assertThrows(CategoryNotFoundError.class, () -> service.removeBudget(wallet, "Кино"));
    }

    @Test
    void renamesCategoryWithOperationsAndBudget() {
        expense("300", "Такси");
        service.setBudget(wallet, "Такси", new BigDecimal("2000"));

        service.renameCategory(wallet, "такси", "Транспорт");

        assertEquals(List.of("Транспорт"), wallet.categories());
        assertEquals(new BigDecimal("300"), wallet.expenseByCategory("Транспорт"));
        assertEquals(Optional.of(new BigDecimal("2000.00")), wallet.budget("Транспорт"));
    }

    @Test
    void renameValidation() {
        service.addCategory(wallet, "Еда");
        service.addCategory(wallet, "Кафе");

        assertThrows(CategoryNotFoundError.class, () -> service.renameCategory(wallet, "Кино", "Театр"));
        assertThrows(ValidationError.class, () -> service.renameCategory(wallet, "Еда", "кафе"));
        assertThrows(ValidationError.class, () -> service.renameCategory(wallet, "Еда", "Еда"));
        service.renameCategory(wallet, "Еда", "ЕДА");
        assertEquals(List.of("ЕДА", "Кафе"), wallet.categories());
    }

    @Test
    void deletesOnlyEmptyCategory() {
        expense("300", "Еда");
        service.addCategory(wallet, "Подарки");

        assertThrows(ValidationError.class, () -> service.deleteCategory(wallet, "Еда"));
        assertEquals("Подарки", service.deleteCategory(wallet, "подарки"));
        assertFalse(wallet.hasCategory("Подарки"));
        assertThrows(ValidationError.class, () -> service.addCategory(wallet, "еда"));
    }
}
