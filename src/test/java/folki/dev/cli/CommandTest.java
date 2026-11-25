package folki.dev.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import folki.dev.core.exceptions.ValidationError;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class CommandTest {
    @Test
    void parsesNameArgsAndOptions() {
        Command command = Command.parse("  EXPENSE 3000 Коммунальные услуги --desc \"свет и вода\" --date 2026-11-10");

        assertEquals("expense", command.name());
        assertEquals(List.of("3000", "Коммунальные", "услуги"), command.args());
        assertEquals("свет и вода", command.option("desc"));
        assertEquals(LocalDate.of(2026, 11, 10), command.dateOption("date"));
    }

    @Test
    void quotedArgumentKeepsSpaces() {
        Command command = Command.parse("category rename \"Коммунальные услуги\" ЖКХ");

        assertEquals(List.of("rename", "Коммунальные услуги", "ЖКХ"), command.args());
    }

    @Test
    void joinArgsGluesCategoryWithoutQuotes() {
        Command command = Command.parse("expense 3000 Коммунальные   услуги");

        assertEquals("Коммунальные услуги", command.joinArgs(1, "usage"));
    }

    @Test
    void listOptionSplitsByComma() {
        Command command = Command.parse("stats --categories \"Еда, Такси,,Кино\"");

        assertEquals(List.of("Еда", "Такси", "Кино"), command.listOption("categories"));
        assertEquals(List.of(), Command.parse("stats").listOption("categories"));
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "stats --from",
                "stats --from --to 2026-01-01",
                "stats --from 2026-01-01 --from 2026-02-01",
                "expense 100 \"Еда",
                "stats --",
                "stats --categories \",,\""
            })
    void rejectsMalformedInput(String line) {
        assertThrows(ValidationError.class, () -> {
            Command command = Command.parse(line);
            command.listOption("categories");
        });
    }

    @Test
    void rejectsBadDateAndUnknownOptions() {
        assertThrows(
                ValidationError.class,
                () -> Command.parse("stats --from 2026-13-01").dateOption("from"));
        assertThrows(
                ValidationError.class, () -> Command.parse("stats --limit 5").allowOnly(Set.of("from"), "u"));
    }

    @Test
    void argumentCountIsChecked() {
        Command command = Command.parse("transfer bob 100 200");

        assertThrows(ValidationError.class, () -> command.expectArgs(2, 2, "u"));
        assertThrows(ValidationError.class, () -> command.requireArg(5, "u"));
        assertNull(command.arg(3));
    }
}
