package folki.dev.cli.format;

import folki.dev.core.MoneyFormat;
import folki.dev.core.entities.Operation;
import java.time.format.DateTimeFormatter;
import java.util.List;
import org.jspecify.annotations.NonNull;

public final class OperationsTable {
    public static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private OperationsTable() {}

    public static @NonNull String render(@NonNull List<Operation> operations, @NonNull String indent) {
        TextTable table = new TextTable("№", "Дата", "Тип", "Категория", "Сумма", "Описание").alignRight(0, 4);
        for (Operation op : operations) {
            table.addRow(
                    String.valueOf(op.id()),
                    op.dateTime().format(DATE_TIME),
                    op.type().title,
                    op.category(),
                    MoneyFormat.signed(op.amount(), op.isIncome()),
                    describe(op));
        }
        return table.render(indent);
    }

    private static @NonNull String describe(@NonNull Operation op) {
        String counterparty = op.counterparty();
        if (counterparty == null) {
            return op.description();
        }
        String direction = (op.isIncome() ? "от " : "для ") + counterparty;
        return op.description().isEmpty() ? direction : op.description() + " (" + direction + ")";
    }
}
