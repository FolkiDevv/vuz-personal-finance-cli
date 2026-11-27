package folki.dev.cli;

import folki.dev.core.Interaction;
import java.io.Console;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;
import org.jspecify.annotations.Nullable;

public final class CliInteraction extends Interaction {
    private final Scanner scanner;
    private final boolean consoleSwitchedToUtf8;

    /** Обычный запуск: ввод читается в кодировке вывода, см. {@link #inputCharset}. */
    public CliInteraction() {
        this(false);
    }

    /**
     * @param consoleSwitchedToUtf8 консоль переключена на UTF-8 уже после старта JVM (см. {@code WindowsConsole}),
     *     поэтому ввод читаем как UTF-8, а не в кодировке, определённой при старте
     */
    public CliInteraction(boolean consoleSwitchedToUtf8) {
        this.consoleSwitchedToUtf8 = consoleSwitchedToUtf8;
        this.scanner = new Scanner(System.in, consoleSwitchedToUtf8 ? StandardCharsets.UTF_8 : defaultInputCharset());
    }

    @Override
    public void print(String message) {
        System.out.println(message);
    }

    @Override
    public void printPrompt(String prompt) {
        System.out.print(prompt);
        System.out.flush();
    }

    @Override
    public String read() {
        return scanner.nextLine();
    }

    @Override
    @SuppressWarnings("SystemConsoleNull") // NullAway всё равно считает System.console() nullable
    public String readPassword() {
        Console console = System.console();
        // при перенаправленном вводе (пайп, файл, IDE) терминала нет — читаем пароль обычной строкой
        if (console == null || !console.isTerminal()) {
            return read();
        }
        char[] chars = console.readPassword();
        if (chars == null) {
            return read();
        }
        String password = new String(chars);
        // Console декодирует ввод в кодировке, определённой при старте JVM, а консоль уже в UTF-8:
        // возвращаем байты как были и декодируем их правильно, иначе не-латинский пароль исказится
        return consoleSwitchedToUtf8
                ? new String(password.getBytes(console.charset()), StandardCharsets.UTF_8)
                : password;
    }

    private static Charset defaultInputCharset() {
        return inputCharset(System.getProperty("stdout.encoding"), System.getProperty("stdin.encoding"));
    }

    /**
     * Ввод приходит оттуда же, куда уходит вывод (терминал, консоль IDE), поэтому читаем его в кодировке вывода.
     * IntelliJ IDEA задаёт JVM только кодировку вывода (UTF-8), а {@code stdin.encoding} остаётся системной
     * (cp437/Cp1252) — по ней кириллица из консоли IDE превращалась в «Ð–Ð²Ð°...». В обычном терминале обе
     * кодировки совпадают.
     */
    static Charset inputCharset(@Nullable String stdoutEncoding, @Nullable String stdinEncoding) {
        for (String name : new String[] {stdoutEncoding, stdinEncoding}) {
            if (name == null) {
                continue;
            }
            try {
                return Charset.forName(name);
            } catch (IllegalArgumentException e) {
                // неизвестная кодировка — пробуем следующую
            }
        }
        return StandardCharsets.UTF_8;
    }
}
