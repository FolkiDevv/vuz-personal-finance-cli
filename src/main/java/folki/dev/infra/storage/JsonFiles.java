package folki.dev.infra.storage;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.time.format.DateTimeParseException;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class JsonFiles {
    public static final Gson GSON =
            new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private static final int MOVE_ATTEMPTS = 5;
    private static final Duration MOVE_RETRY_DELAY = Duration.ofMillis(50);

    private JsonFiles() {}

    public static <T> @Nullable T read(@NonNull Path file, @NonNull Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return GSON.fromJson(reader, type);
        }
    }

    /**
     * Пишет JSON во временный файл рядом с целевым и затем заменяет целевой файл. Если запись оборвётся на середине,
     * старый файл останется целым.
     */
    public static void writeAtomically(@NonNull Path file, @NonNull Object data) throws IOException {
        Path dir = file.toAbsolutePath().getParent();
        Files.createDirectories(dir);
        Path tmp = Files.createTempFile(dir, file.getFileName().toString(), ".tmp");
        try {
            try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
                GSON.toJson(data, writer);
            }
            replace(tmp, file);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    /** Понятное пользователю описание ошибки чтения JSON-файла, без внутренностей Gson. */
    public static @NonNull String describeReadError(@NonNull Exception e) {
        if (e instanceof JsonParseException) {
            return "файл повреждён: это не корректный JSON";
        }
        if (e instanceof DateTimeParseException) {
            return "некорректная дата в файле";
        }
        if (e instanceof IOException) {
            return "ошибка чтения файла (" + e.getClass().getSimpleName() + ")";
        }
        return "некорректные данные: " + e.getMessage();
    }

    private static void replace(@NonNull Path tmp, @NonNull Path file) throws IOException {
        for (int attempt = 1; ; attempt++) {
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                return;
            } catch (AtomicMoveNotSupportedException e) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (AccessDeniedException e) {
                // на Windows файл может быть ненадолго занят антивирусом или индексатором — пробуем ещё раз
                if (attempt >= MOVE_ATTEMPTS) {
                    throw e;
                }
                sleepBeforeRetry();
            }
        }
    }

    private static void sleepBeforeRetry() throws IOException {
        try {
            Thread.sleep(MOVE_RETRY_DELAY);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("запись прервана", e);
        }
    }
}
