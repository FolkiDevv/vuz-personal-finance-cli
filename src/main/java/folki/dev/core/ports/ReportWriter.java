package folki.dev.core.ports;

import java.nio.file.Path;

/** Запись текстового отчёта в файл. */
@FunctionalInterface
public interface ReportWriter {
    void write(Path file, String content);
}
