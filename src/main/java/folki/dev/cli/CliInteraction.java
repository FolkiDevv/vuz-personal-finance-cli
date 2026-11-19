package folki.dev.cli;

import folki.dev.core.Interaction;
import java.io.Console;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Scanner;

public final class CliInteraction extends Interaction {
    private final Scanner scanner = new Scanner(System.in, inputCharset());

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
        char[] password = console.readPassword();
        return password == null ? read() : new String(password);
    }

    private static Charset inputCharset() {
        String name = System.getProperty("stdin.encoding");
        try {
            return name != null ? Charset.forName(name) : StandardCharsets.UTF_8;
        } catch (IllegalArgumentException e) {
            return StandardCharsets.UTF_8;
        }
    }
}
