package folki.dev.infra.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.TempDirs;
import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.FailToLoadStorageError;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class JsonStorageTest {
    private static final LocalDateTime DATE = LocalDateTime.of(2026, 11, 16, 19, 30, 5);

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
    void savesAndLoadsUsers() {
        Path file = tempDir.resolve("users.json");
        JsonUserRepository repository = JsonUserRepository.load(file);
        repository.save(new User("alice", "hash", "salt"));

        JsonUserRepository reloaded = JsonUserRepository.load(file);
        User alice = reloaded.findByLogin("alice");

        assertNotNull(alice);
        assertEquals("hash", alice.passwordHash);
        assertEquals("salt", alice.salt);
        assertNull(reloaded.findByLogin("bob"));
    }

    @Test
    void savesAndLoadsWallet() {
        Wallet wallet = new Wallet("alice");
        wallet.addOperation(OperationType.INCOME, new BigDecimal("20000.00"), "Зарплата", "аванс", DATE, null);
        wallet.addOperation(OperationType.EXPENSE, new BigDecimal("1500.50"), "Переводы", "", DATE, "bob");
        wallet.addCategory("Пустая");
        wallet.setBudget("Еда", new BigDecimal("4000.00"));
        new JsonWalletRepository(tempDir).save(wallet);

        Wallet loaded = new JsonWalletRepository(tempDir).load("alice");

        assertEquals(wallet.operations(), loaded.operations());
        assertEquals(wallet.categories(), loaded.categories());
        assertEquals(Optional.of(new BigDecimal("4000.00")), loaded.budget("еда"));
        assertEquals(new BigDecimal("18499.50"), loaded.balance());
        Operation transfer = loaded.operations().get(1);
        assertEquals("bob", transfer.counterparty());
    }

    @Test
    void missingFilesGiveEmptyData() {
        assertTrue(JsonUserRepository.load(tempDir.resolve("absent.json"))
                .findAll()
                .isEmpty());
        assertTrue(new JsonWalletRepository(tempDir).load("alice").operations().isEmpty());
    }

    @Test
    void repositoryKeepsWalletsInMemory() {
        JsonWalletRepository repository = new JsonWalletRepository(tempDir);

        Wallet first = repository.load("alice");

        assertSame(first, repository.load("alice"));
    }

    @Test
    void corruptedFilesAreReported() throws Exception {
        Files.writeString(tempDir.resolve("users.json"), "{ not json");
        Files.writeString(tempDir.resolve("alice.json"), "{\"owner\": \"alice\", \"operations\": [{\"id\": 1}]}");
        Files.writeString(tempDir.resolve("bob.json"), "{\"owner\": \"alice\"}");

        assertThrows(FailToLoadStorageError.class, () -> JsonUserRepository.load(tempDir.resolve("users.json")));
        assertThrows(FailToLoadStorageError.class, () -> new JsonWalletRepository(tempDir).load("alice"));
        assertThrows(FailToLoadStorageError.class, () -> new JsonWalletRepository(tempDir).load("bob"));
    }
}
