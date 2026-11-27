package folki.dev.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class CliInteractionTest {
    @Test
    void inputUsesOutputEncodingLikeIdeaConsole() {
        // так запускает IntelliJ IDEA: вывод в UTF-8, stdin.encoding системная
        assertEquals(StandardCharsets.UTF_8, CliInteraction.inputCharset("UTF-8", "Cp1252"));
    }

    @Test
    void fallsBackToStdinEncodingThenUtf8() {
        assertEquals(Charset.forName("cp866"), CliInteraction.inputCharset(null, "cp866"));
        assertEquals(Charset.forName("cp866"), CliInteraction.inputCharset("no-such-charset", "cp866"));
        assertEquals(StandardCharsets.UTF_8, CliInteraction.inputCharset(null, null));
    }
}
