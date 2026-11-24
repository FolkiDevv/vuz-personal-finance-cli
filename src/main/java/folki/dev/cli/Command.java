package folki.dev.cli;

import folki.dev.core.exceptions.ValidationError;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Разобранная строка вида {@code команда аргументы --опция значение}. Аргумент или значение с пробелами берётся в
 * двойные кавычки: {@code expense 3000 "Коммунальные услуги" --desc "свет и вода"}.
 */
public record Command(String name, List<String> args, Map<String, String> options) {
    private static final String OPTION_PREFIX = "--";
    private static final char QUOTE = '"';

    public static @NonNull Command parse(@NonNull String line) {
        List<String> tokens = tokenize(line);
        if (tokens.isEmpty()) {
            throw new ValidationError("Пустая команда, введите help");
        }
        List<String> args = new ArrayList<>();
        Map<String, String> options = new HashMap<>();

        for (int i = 1; i < tokens.size(); i++) {
            String token = tokens.get(i);
            if (!token.startsWith(OPTION_PREFIX)) {
                args.add(token);
                continue;
            }
            String option = token.substring(OPTION_PREFIX.length()).toLowerCase(Locale.ROOT);
            if (option.isEmpty()) {
                throw new ValidationError("После -- должно идти имя параметра, например --desc");
            }
            if (i + 1 >= tokens.size() || tokens.get(i + 1).startsWith(OPTION_PREFIX)) {
                throw new ValidationError("Для параметра " + token + " не указано значение");
            }
            if (options.put(option, tokens.get(++i)) != null) {
                throw new ValidationError("Параметр " + token + " указан несколько раз");
            }
        }
        return new Command(tokens.getFirst().toLowerCase(Locale.ROOT), args, options);
    }

    /** Делит строку по пробелам, учитывая двойные кавычки. */
    static @NonNull List<String> tokenize(@NonNull String line) {
        List<String> tokens = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean inQuotes = false;
        boolean hasToken = false;

        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == QUOTE) {
                inQuotes = !inQuotes;
                hasToken = true;
            } else if (Character.isWhitespace(c) && !inQuotes) {
                if (hasToken) {
                    tokens.add(current.toString());
                    current.setLength(0);
                    hasToken = false;
                }
            } else {
                current.append(c);
                hasToken = true;
            }
        }
        if (inQuotes) {
            throw new ValidationError("Не закрыта кавычка \" в команде");
        }
        if (hasToken) {
            tokens.add(current.toString());
        }
        return tokens;
    }

    public @Nullable String arg(int index) {
        return index < args.size() ? args.get(index) : null;
    }

    public @NonNull String requireArg(int index, @NonNull String usage) {
        String value = arg(index);
        if (value == null || value.isBlank()) {
            throw new ValidationError("Не хватает аргументов. Использование: " + usage);
        }
        return value;
    }

    /** Склеивает через пробел все аргументы начиная с {@code from}: так категорию можно писать без кавычек. */
    public @NonNull String joinArgs(int from, @NonNull String usage) {
        requireArg(from, usage);
        return String.join(" ", args.subList(from, args.size()));
    }

    public void expectArgs(int min, int max, @NonNull String usage) {
        if (args.size() < min) {
            throw new ValidationError("Не хватает аргументов. Использование: " + usage);
        }
        if (args.size() > max) {
            throw new ValidationError("Лишние аргументы: " + String.join(" ", args.subList(max, args.size()))
                    + ". Если значение с пробелами, возьмите его в кавычки. Использование: " + usage);
        }
    }

    public void allowOnly(@NonNull Set<String> allowedOptions, @NonNull String usage) {
        for (String option : options.keySet()) {
            if (!allowedOptions.contains(option)) {
                throw new ValidationError("Неизвестный параметр --" + option + ". Использование: " + usage);
            }
        }
    }

    public @Nullable String option(@NonNull String option) {
        return options.get(option);
    }

    public @Nullable Path pathOption(@NonNull String option) {
        String value = options.get(option);
        return value == null ? null : toPath(value);
    }

    public @NonNull Path pathArg(int index, @NonNull String usage) {
        return toPath(requireArg(index, usage));
    }

    private static @NonNull Path toPath(@NonNull String value) {
        try {
            return Path.of(value);
        } catch (InvalidPathException e) {
            throw new ValidationError("Некорректный путь к файлу: " + value);
        }
    }

    public @Nullable LocalDate dateOption(@NonNull String option) {
        String value = options.get(option);
        if (value == null) {
            return null;
        }
        try {
            return LocalDate.parse(value);
        } catch (DateTimeParseException e) {
            throw new ValidationError(
                    "Некорректная дата --" + option + ": " + value + ". Формат ГГГГ-ММ-ДД, например 2026-11-16");
        }
    }

    /** Значение-список через запятую: {@code --categories "Еда,Такси"}. */
    public @NonNull List<String> listOption(@NonNull String option) {
        String value = options.get(option);
        if (value == null) {
            return List.of();
        }
        List<String> items = Arrays.stream(value.split(",", -1))
                .map(String::strip)
                .filter(item -> !item.isEmpty())
                .toList();
        if (items.isEmpty()) {
            throw new ValidationError("Список --" + option + " пуст. Пример: --" + option + " \"Еда,Такси\"");
        }
        return items;
    }
}
