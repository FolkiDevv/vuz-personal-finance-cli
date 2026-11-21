package folki.dev.cli.format;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NonNull;

/** Простая текстовая таблица с выравниванием колонок по ширине. */
public final class TextTable {
    private static final String COLUMN_GAP = "  ";

    private final List<String> headers;
    private final List<List<String>> rows = new ArrayList<>();
    private final Set<Integer> rightAligned = new HashSet<>();

    public TextTable(String... headers) {
        this.headers = List.of(headers);
    }

    public @NonNull TextTable alignRight(int... columns) {
        Arrays.stream(columns).forEach(rightAligned::add);
        return this;
    }

    public @NonNull TextTable addRow(String... cells) {
        if (cells.length != headers.size()) {
            throw new IllegalArgumentException("Ожидалось " + headers.size() + " колонок, получено " + cells.length);
        }
        rows.add(List.of(cells));
        return this;
    }

    public boolean isEmpty() {
        return rows.isEmpty();
    }

    public @NonNull String render(@NonNull String indent) {
        int[] widths = new int[headers.size()];
        for (int i = 0; i < widths.length; i++) {
            widths[i] = headers.get(i).length();
            for (List<String> row : rows) {
                widths[i] = Math.max(widths[i], row.get(i).length());
            }
        }

        StringBuilder out = new StringBuilder();
        appendRow(out, indent, headers, widths);
        out.append(indent);
        for (int i = 0; i < widths.length; i++) {
            out.append("-".repeat(widths[i])).append(i + 1 < widths.length ? COLUMN_GAP : "");
        }
        out.append('\n');
        for (List<String> row : rows) {
            appendRow(out, indent, row, widths);
        }
        return out.toString().stripTrailing();
    }

    private void appendRow(
            @NonNull StringBuilder out, @NonNull String indent, @NonNull List<String> cells, int @NonNull [] widths) {
        StringBuilder line = new StringBuilder(indent);
        for (int i = 0; i < cells.size(); i++) {
            String cell = cells.get(i);
            String padding = " ".repeat(widths[i] - cell.length());
            line.append(rightAligned.contains(i) ? padding + cell : cell + padding);
            if (i + 1 < cells.size()) {
                line.append(COLUMN_GAP);
            }
        }
        out.append(line.toString().stripTrailing()).append('\n');
    }
}
