package folki.dev.infra.console;

import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.logging.Logger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Консоль Windows по умолчанию работает в OEM-кодировке (437, 866), в которой кириллица выводится вопросами, а в
 * 437 её нельзя и ввести. При запуске в такой консоли переключаем её на UTF-8 (как {@code chcp 65001}), а при выходе
 * возвращаем прежнюю кодовую страницу, чтобы не сломать окно терминала пользователю.
 */
public final class WindowsConsole {
    private static final Logger LOG = Logger.getLogger(WindowsConsole.class.getName());
    private static final int UTF8_CODE_PAGE = 65001;
    private static final Pattern CODE_PAGE = Pattern.compile("(\\d+)\\D*$");

    private WindowsConsole() {}

    /**
     * Переключает консоль на UTF-8, если программа запущена в консоли Windows с другой кодировкой, и перенастраивает
     * {@code System.out} и {@code System.err}.
     *
     * @return исходная кодовая страница, которую нужно вернуть при выходе, или {@code null}, если ничего не менялось
     */
    @SuppressWarnings("SystemConsoleNull") // NullAway считает System.console() nullable
    public static @Nullable Integer switchToUtf8() {
        boolean windows =
                System.getProperty("os.name", "").toLowerCase(Locale.ROOT).startsWith("windows");
        if (!windows || System.console() == null || !System.console().isTerminal()) {
            return null;
        }
        Integer original = currentCodePage();
        if (original == null || original == UTF8_CODE_PAGE) {
            return null;
        }
        Integer switched = setCodePage(UTF8_CODE_PAGE) ? currentCodePage() : null;
        if (switched == null || switched != UTF8_CODE_PAGE) {
            LOG.warning("Не удалось переключить консоль на UTF-8, кодовая страница: " + switched);
            return null;
        }
        System.setOut(new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8));
        System.setErr(new PrintStream(new FileOutputStream(FileDescriptor.err), true, StandardCharsets.UTF_8));
        LOG.info("Кодовая страница консоли переключена с " + original + " на UTF-8");
        return original;
    }

    public static boolean setCodePage(int codePage) {
        try {
            // stdin наследуем: если перенаправить все потоки, Java запускает процесс без консоли (CREATE_NO_WINDOW),
            // и chcp меняет не нашу консоль
            Process process = new ProcessBuilder("cmd", "/c", "chcp " + codePage + " >nul")
                    .redirectInput(ProcessBuilder.Redirect.INHERIT)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            return process.waitFor() == 0;
        } catch (IOException e) {
            LOG.warning("Не удалось сменить кодовую страницу консоли: " + e);
            return false;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static @Nullable Integer currentCodePage() {
        try {
            Process process = new ProcessBuilder("cmd", "/c", "chcp")
                    .redirectInput(ProcessBuilder.Redirect.INHERIT)
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .start();
            String output;
            try (InputStream in = process.getInputStream()) {
                output = new String(in.readAllBytes(), StandardCharsets.US_ASCII).strip();
            }
            if (process.waitFor() != 0) {
                return null;
            }
            // «Active code page: 437» / «Текущая кодовая страница: 866» — номер всегда в конце строки
            Matcher matcher = CODE_PAGE.matcher(output);
            return matcher.find() ? Integer.valueOf(matcher.group(1)) : null;
        } catch (IOException | NumberFormatException e) {
            LOG.warning("Не удалось узнать кодовую страницу консоли: " + e);
            return null;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return null;
        }
    }
}
