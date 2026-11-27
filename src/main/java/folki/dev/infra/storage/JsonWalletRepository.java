package folki.dev.infra.storage;

import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.FailToLoadStorageError;
import folki.dev.core.exceptions.FailToSaveStorageError;
import folki.dev.core.ports.WalletRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;

/** Кошельки в памяти, каждый кошелёк на диске — отдельный файл {@code <логин>.json}. */
public final class JsonWalletRepository implements WalletRepository {
    private static final Logger LOG = Logger.getLogger(JsonWalletRepository.class.getName());

    private final Path dir;
    private final Map<String, Wallet> wallets = new HashMap<>();

    public JsonWalletRepository(Path dir) {
        this.dir = dir;
    }

    @Override
    public Wallet load(String owner) {
        Wallet cached = wallets.get(owner);
        if (cached != null) {
            return cached;
        }
        Wallet wallet = readFromFile(owner);
        wallets.put(owner, wallet);
        return wallet;
    }

    @Override
    public void save(Wallet wallet) {
        wallets.put(wallet.owner(), wallet);
        Path file = fileFor(wallet.owner());
        try {
            JsonFiles.writeAtomically(file, WalletJson.fromWallet(wallet));
            LOG.info("Кошелёк " + wallet.owner() + " сохранён в " + file);
        } catch (IOException e) {
            throw new FailToSaveStorageError("Не удалось сохранить кошелёк в " + file + ": " + e.getMessage());
        }
    }

    private @NonNull Wallet readFromFile(@NonNull String owner) {
        Path file = fileFor(owner);
        if (!Files.isRegularFile(file)) {
            LOG.info("Файл кошелька " + file + " не найден, создан пустой кошелёк");
            return new Wallet(owner);
        }
        try {
            WalletJson json = JsonFiles.read(file, WalletJson.class);
            if (json == null) {
                return new Wallet(owner);
            }
            Wallet wallet = json.toWallet();
            if (!wallet.owner().equals(owner)) {
                throw new IllegalArgumentException("файл принадлежит пользователю " + wallet.owner());
            }
            LOG.info("Кошелёк " + owner + " загружен из " + file + ": операций "
                    + wallet.operations().size());
            return wallet;
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "Ошибка загрузки " + file, e);
            throw new FailToLoadStorageError("Не удалось загрузить кошелёк из " + file.toAbsolutePath() + ": "
                    + JsonFiles.describeReadError(e) + ". Исправьте файл или восстановите его из резервной копии");
        }
    }

    private @NonNull Path fileFor(@NonNull String owner) {
        return dir.resolve(owner + ".json");
    }
}
