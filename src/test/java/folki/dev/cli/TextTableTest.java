package folki.dev.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import folki.dev.cli.format.TextTable;
import org.junit.jupiter.api.Test;

class TextTableTest {
    @Test
    void alignsColumns() {
        String table = new TextTable("Категория", "Сумма")
                .alignRight(1)
                .addRow("Еда", "800.0")
                .addRow("Коммунальные услуги", "3,000.0")
                .render("");

        assertEquals("""
                Категория              Сумма
                -------------------  -------
                Еда                    800.0
                Коммунальные услуги  3,000.0""", table);
    }

    @Test
    void rowMustHaveAllColumns() {
        assertThrows(IllegalArgumentException.class, () -> new TextTable("a", "b").addRow("only one"));
    }
}
