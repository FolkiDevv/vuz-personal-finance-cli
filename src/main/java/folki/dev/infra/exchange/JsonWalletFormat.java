package folki.dev.infra.exchange;

import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.FileAccessError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.WalletFormat;
import folki.dev.infra.storage.JsonFiles;
import folki.dev.infra.storage.WalletJson;
import java.io.IOException;
import java.nio.file.Path;

/** Полный снимок кошелька в JSON: категории, бюджеты и операции. Тот же формат, что и файлы хранилища. */
public final class JsonWalletFormat implements WalletFormat {
    @Override
    public String extension() {
        return "json";
    }

    @Override
    public String contents() {
        return "полный снимок: операции, категории и бюджеты";
    }

    @Override
    public void write(Wallet wallet, Path file) {
        try {
            JsonFiles.writeAtomically(file, WalletJson.fromWallet(wallet));
        } catch (IOException e) {
            throw new FileAccessError("Не удалось записать " + file + ": " + e.getMessage());
        }
    }

    @Override
    public Wallet read(Path file, String owner) {
        try {
            WalletJson json = JsonFiles.read(file, WalletJson.class);
            if (json == null) {
                throw new ValidationError("Файл " + file.getFileName() + " пуст");
            }
            return json.toWallet();
        } catch (IOException e) {
            throw new FileAccessError("Не удалось прочитать " + file + ": " + e.getMessage());
        } catch (ValidationError e) {
            throw e;
        } catch (RuntimeException e) {
            throw new ValidationError("Файл " + file.getFileName() + " не похож на снимок кошелька: " + e.getMessage());
        }
    }
}
