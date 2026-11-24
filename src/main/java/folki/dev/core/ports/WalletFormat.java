package folki.dev.core.ports;

import folki.dev.core.entities.Wallet;
import java.nio.file.Path;

/** Формат файла для экспорта и импорта данных кошелька. */
public interface WalletFormat {
    /** Расширение файла без точки, по нему выбирается формат: {@code csv}, {@code json}. */
    String extension();

    /** Что именно попадает в файл — для сообщения пользователю. */
    String contents();

    void write(Wallet wallet, Path file);

    /**
     * Читает файл в отдельный кошелёк, не связанный с хранилищем. Дальше {@code ExchangeService} сам решает, что из
     * него перенести в кошелёк пользователя.
     */
    Wallet read(Path file, String owner);
}
