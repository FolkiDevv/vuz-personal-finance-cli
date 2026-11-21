package folki.dev.core.services;

import folki.dev.core.exceptions.ValidationError;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;

/** Проверка названий категорий и текстовых описаний операций. */
public final class CategoryNames {
    public static final int MAX_LENGTH = 40;
    public static final int MAX_DESCRIPTION_LENGTH = 100;
    private static final Pattern SPACES = Pattern.compile("\\s+");
    private static final Pattern FORBIDDEN = Pattern.compile("[,;\"]");

    private CategoryNames() {}

    /** Убирает лишние пробелы и проверяет название. Запятая запрещена: через неё перечисляют категории в фильтре. */
    public static @NonNull String normalize(@NonNull String raw) {
        String name = SPACES.matcher(raw.strip()).replaceAll(" ");
        if (name.isEmpty()) {
            throw new ValidationError("Название категории не может быть пустым");
        }
        if (name.length() > MAX_LENGTH) {
            throw new ValidationError("Название категории длиннее " + MAX_LENGTH + " символов: " + name);
        }
        if (FORBIDDEN.matcher(name).find()) {
            throw new ValidationError("Название категории не может содержать символы , ; \" — получено: " + name);
        }
        return name;
    }

    public static @NonNull String description(@NonNull String raw) {
        String description = SPACES.matcher(raw.strip()).replaceAll(" ");
        if (description.length() > MAX_DESCRIPTION_LENGTH) {
            throw new ValidationError("Описание длиннее " + MAX_DESCRIPTION_LENGTH + " символов");
        }
        return description;
    }
}
