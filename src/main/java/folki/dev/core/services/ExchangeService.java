package folki.dev.core.services;

import folki.dev.core.entities.Operation;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.FileAccessError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.WalletFormat;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.jspecify.annotations.NonNull;

/** Экспорт и импорт данных кошелька в файлы разных форматов (формат выбирается по расширению). */
public final class ExchangeService {
    private static final Logger LOG = Logger.getLogger(ExchangeService.class.getName());

    private final Map<String, WalletFormat> formats = new LinkedHashMap<>();

    public ExchangeService(List<WalletFormat> formats) {
        formats.forEach(format -> this.formats.put(format.extension(), format));
    }

    public record ImportResult(int added, int skipped, int budgets) {}

    /** Пишет кошелёк в файл и возвращает описание содержимого файла. */
    public @NonNull String export(@NonNull Wallet wallet, @NonNull Path file) {
        WalletFormat format = formatFor(file);
        format.write(wallet, file);
        LOG.info("Кошелёк " + wallet.owner() + " экспортирован в " + file);
        return format.contents();
    }

    /**
     * Добавляет в кошелёк данные из файла. Операции, которые уже есть в кошельке (тот же тип, сумма, категория, дата
     * и описание), пропускаются, поэтому повторный импорт того же файла ничего не задвоит. Бюджеты из файла
     * перезаписывают бюджеты кошелька. Если в файле есть ошибка, кошелёк не меняется.
     */
    public @NonNull ImportResult importInto(@NonNull Wallet wallet, @NonNull Path file) {
        WalletFormat format = formatFor(file);
        if (!Files.isRegularFile(file)) {
            throw new FileAccessError("Файл не найден: " + file.toAbsolutePath());
        }
        Wallet source = format.read(file, wallet.owner());

        // сначала проверяем всё, потом меняем кошелёк — чтобы ошибка в середине файла не оставила его наполовину
        List<String> categories =
                source.categories().stream().map(CategoryNames::normalize).toList();
        List<Operation> operations = source.operations().stream()
                .sorted(Comparator.comparing(Operation::dateTime).thenComparing(Operation::id))
                .map(ExchangeService::validated)
                .toList();
        Map<String, BigDecimal> budgets = new LinkedHashMap<>();
        source.budgets()
                .forEach((category, limit) -> budgets.put(CategoryNames.normalize(category), Amounts.validate(limit)));

        Set<String> known = wallet.operations().stream()
                .map(ExchangeService::signature)
                .collect(Collectors.toCollection(HashSet::new));
        categories.forEach(wallet::addCategory);
        List<Operation> added = new ArrayList<>();
        for (Operation op : operations) {
            if (known.add(signature(op))) {
                added.add(wallet.addOperation(
                        op.type(), op.amount(), op.category(), op.description(), op.dateTime(), op.counterparty()));
            }
        }
        budgets.forEach(wallet::setBudget);

        LOG.info("В кошелёк " + wallet.owner() + " импортировано из " + file + ": операций " + added.size()
                + ", бюджетов " + budgets.size());
        return new ImportResult(added.size(), operations.size() - added.size(), budgets.size());
    }

    public @NonNull String supportedExtensions() {
        return formats.keySet().stream().map(ext -> "." + ext).collect(Collectors.joining(", "));
    }

    private @NonNull WalletFormat formatFor(@NonNull Path file) {
        String name = file.getFileName() == null ? "" : file.getFileName().toString();
        int dot = name.lastIndexOf('.');
        WalletFormat format =
                dot < 0 ? null : formats.get(name.substring(dot + 1).toLowerCase(Locale.ROOT));
        if (format == null) {
            throw new ValidationError(
                    "Не удалось определить формат файла " + name + ". Поддерживаются: " + supportedExtensions());
        }
        return format;
    }

    private static @NonNull Operation validated(@NonNull Operation op) {
        return new Operation(
                op.id(),
                op.type(),
                Amounts.validate(op.amount()),
                CategoryNames.normalize(op.category()),
                CategoryNames.description(op.description()),
                op.dateTime(),
                op.counterparty());
    }

    private static @NonNull String signature(@NonNull Operation op) {
        return String.join(
                "|",
                op.type().name(),
                op.amount().stripTrailingZeros().toPlainString(),
                Wallet.key(op.category()),
                op.dateTime().toString(),
                op.description(),
                String.valueOf(op.counterparty()));
    }
}
