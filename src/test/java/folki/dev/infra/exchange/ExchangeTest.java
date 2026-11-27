package folki.dev.infra.exchange;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.TempDirs;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.FileAccessError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.services.ExchangeService;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class ExchangeTest {
    private static final LocalDateTime DATE = LocalDateTime.of(2026, 11, 20, 12, 0);

    private Path tempDir;

    @BeforeEach
    void createDir() throws Exception {
        tempDir = TempDirs.create();
    }

    @AfterEach
    void deleteDir() throws Exception {
        TempDirs.delete(tempDir);
    }

    private final ExchangeService exchange =
            new ExchangeService(List.of(new CsvWalletFormat(), new JsonWalletFormat()));
    private final Wallet source = new Wallet("alice");

    @BeforeEach
    void setUp() {
        source.addOperation(OperationType.INCOME, new BigDecimal("20000.00"), "Зарплата", "", DATE, null);
        source.addOperation(
                OperationType.EXPENSE, new BigDecimal("300.00"), "Еда", "обед, \"столовая\"", DATE.plusHours(1), null);
        source.addOperation(OperationType.EXPENSE, new BigDecimal("100.00"), "Переводы", "=1+1", DATE, "bob");
        source.setBudget("Еда", new BigDecimal("4000.00"));
    }

    @Test
    void csvRoundTripKeepsOperationsButNotBudgets() {
        Path file = tempDir.resolve("ops.csv");
        exchange.export(source, file);

        Wallet target = new Wallet("bob");
        ExchangeService.ImportResult result = exchange.importInto(target, file);

        assertEquals(new ExchangeService.ImportResult(3, 0, 0), result);
        assertEquals(source.balance(), target.balance());
        assertEquals("=1+1", target.operations().get(1).description());
        assertEquals("обед, \"столовая\"", target.operations().get(2).description());
        assertEquals("bob", target.operations().get(1).counterparty());
        assertTrue(target.budgets().isEmpty());
    }

    @Test
    void csvEscapesFormulas() throws Exception {
        Path file = tempDir.resolve("ops.csv");
        exchange.export(source, file);

        String content = Files.readString(file);

        assertTrue(content.startsWith(CsvWalletFormat.HEADER));
        assertTrue(content.contains(",'=1+1,"));
    }

    @Test
    void jsonSnapshotKeepsBudgetsAndReimportSkipsDuplicates() {
        Path file = tempDir.resolve("backup.json");
        exchange.export(source, file);
        Wallet target = new Wallet("bob");

        exchange.importInto(target, file);
        ExchangeService.ImportResult second = exchange.importInto(target, file);

        assertEquals(new ExchangeService.ImportResult(0, 3, 1), second);
        assertEquals(3, target.operations().size());
        assertEquals(Optional.of(new BigDecimal("4000.00")), target.budget("Еда"));
    }

    @Test
    void brokenCsvDoesNotChangeWallet() throws Exception {
        Path file = tempDir.resolve("broken.csv");
        Files.writeString(
                file,
                CsvWalletFormat.HEADER + "\n1,2026-11-20T12:00,INCOME,Зарплата,100,,\n"
                        + "2,2026-11-20T12:00,EXPENSE,Еда,-5,,\n");
        Wallet target = new Wallet("bob");

        assertThrows(ValidationError.class, () -> exchange.importInto(target, file));
        assertTrue(target.operations().isEmpty());
    }

    @Test
    void reportsWrongHeaderUnknownFormatAndMissingFile() throws Exception {
        Path noHeader = tempDir.resolve("no-header.csv");
        Files.writeString(noHeader, "1,2,3\n");
        Wallet target = new Wallet("bob");

        assertThrows(ValidationError.class, () -> exchange.importInto(target, noHeader));
        assertThrows(ValidationError.class, () -> exchange.importInto(target, tempDir.resolve("data.xml")));
        assertThrows(FileAccessError.class, () -> exchange.importInto(target, tempDir.resolve("absent.json")));
    }

    @Test
    void parsesQuotedCsvLine() {
        assertEquals(List.of("a", "b, c", "d \"e\"", ""), CsvWalletFormat.parseLine("a,\"b, c\",\"d \"\"e\"\"\","));
    }
}
