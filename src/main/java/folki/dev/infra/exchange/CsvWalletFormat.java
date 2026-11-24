package folki.dev.infra.exchange;

import folki.dev.core.entities.Operation;
import folki.dev.core.entities.OperationType;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.FileAccessError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.WalletFormat;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/**
 * Операции кошелька в CSV (RFC 4180: разделитель — запятая, поля с запятыми и кавычками берутся в кавычки). Файл
 * открывается в Excel/LibreOffice. Бюджеты в CSV не попадают — для полного снимка есть JSON.
 */
public final class CsvWalletFormat implements WalletFormat {
    static final String HEADER = "id,dateTime,type,category,amount,description,counterparty";
    private static final int COLUMNS = 7;
    private static final char QUOTE = '"';
    private static final char SEPARATOR = ',';
    /** Символы, с которых табличные редакторы начинают формулу. */
    private static final String FORMULA_START = "=+-@";

    @Override
    public String extension() {
        return "csv";
    }

    @Override
    public String contents() {
        return "только операции, без бюджетов";
    }

    @Override
    public void write(Wallet wallet, Path file) {
        List<String> lines = new ArrayList<>();
        lines.add(HEADER);
        wallet.operations().stream()
                .sorted(Comparator.comparing(Operation::dateTime).thenComparing(Operation::id))
                .forEach(op -> lines.add(String.join(
                        String.valueOf(SEPARATOR),
                        String.valueOf(op.id()),
                        op.dateTime().toString(),
                        op.type().name(),
                        escape(op.category()),
                        op.amount().toPlainString(),
                        escape(op.description()),
                        escape(op.counterparty() == null ? "" : op.counterparty()))));
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.write(file, lines, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new FileAccessError("Не удалось записать " + file + ": " + e.getMessage());
        }
    }

    @Override
    public Wallet read(Path file, String owner) {
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new FileAccessError("Не удалось прочитать " + file + ": " + e.getMessage());
        }
        if (lines.isEmpty() || !stripBom(lines.getFirst()).strip().equalsIgnoreCase(HEADER)) {
            throw new ValidationError("Первая строка CSV должна быть заголовком: " + HEADER);
        }

        Wallet wallet = new Wallet(owner);
        for (int i = 1; i < lines.size(); i++) {
            if (lines.get(i).isBlank()) {
                continue;
            }
            try {
                wallet.restoreOperation(parseOperation(i, parseLine(lines.get(i))));
            } catch (ValidationError e) {
                throw new ValidationError("Строка " + (i + 1) + " файла " + file.getFileName() + ": " + e.getMessage());
            }
        }
        return wallet;
    }

    private static @NonNull Operation parseOperation(long id, @NonNull List<String> fields) {
        if (fields.size() != COLUMNS) {
            throw new ValidationError("ожидалось " + COLUMNS + " колонок, получено " + fields.size());
        }
        OperationType type;
        try {
            type = OperationType.valueOf(fields.get(2).strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ValidationError("тип операции должен быть INCOME или EXPENSE, получено: " + fields.get(2));
        }
        BigDecimal amount;
        try {
            amount = new BigDecimal(fields.get(4).strip());
        } catch (NumberFormatException e) {
            throw new ValidationError("некорректная сумма: " + fields.get(4));
        }
        LocalDateTime dateTime;
        try {
            dateTime = LocalDateTime.parse(fields.get(1).strip());
        } catch (DateTimeParseException e) {
            throw new ValidationError("некорректная дата: " + fields.get(1) + ", ожидается 2026-11-16T12:00:00");
        }
        String counterparty = unescape(fields.get(6)).strip();
        return new Operation(
                id,
                type,
                amount,
                unescape(fields.get(3)),
                unescape(fields.get(5)),
                dateTime,
                counterparty.isEmpty() ? null : counterparty);
    }

    /** Разбирает одну строку CSV с учётом кавычек. */
    static @NonNull List<String> parseLine(@NonNull String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        for (int i = 0; i < line.length(); i++) {
            char c = line.charAt(i);
            if (inQuotes) {
                if (c == QUOTE && i + 1 < line.length() && line.charAt(i + 1) == QUOTE) {
                    field.append(QUOTE);
                    i++;
                } else if (c == QUOTE) {
                    inQuotes = false;
                } else {
                    field.append(c);
                }
            } else if (c == QUOTE) {
                inQuotes = true;
            } else if (c == SEPARATOR) {
                fields.add(field.toString());
                field.setLength(0);
            } else {
                field.append(c);
            }
        }
        if (inQuotes) {
            throw new ValidationError("не закрыта кавычка");
        }
        fields.add(field.toString());
        return fields;
    }

    /** Экранирует поле и защищает от CSV-инъекций: значение, похожее на формулу, получает префикс '. */
    static @NonNull String escape(@NonNull String value) {
        String safe = !value.isEmpty() && FORMULA_START.indexOf(value.charAt(0)) >= 0 ? "'" + value : value;
        if (safe.indexOf(SEPARATOR) < 0 && safe.indexOf(QUOTE) < 0 && safe.indexOf('\n') < 0) {
            return safe;
        }
        return QUOTE + safe.replace("\"", "\"\"") + QUOTE;
    }

    static @NonNull String unescape(@NonNull String value) {
        if (value.length() > 1 && value.charAt(0) == '\'' && FORMULA_START.indexOf(value.charAt(1)) >= 0) {
            return value.substring(1);
        }
        return value;
    }

    private static @NonNull String stripBom(@Nullable String line) {
        if (line == null) {
            return "";
        }
        return line.startsWith("﻿") ? line.substring(1) : line;
    }
}
