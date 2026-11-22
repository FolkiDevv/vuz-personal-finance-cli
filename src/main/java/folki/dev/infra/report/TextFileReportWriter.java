package folki.dev.infra.report;

import folki.dev.core.exceptions.FileAccessError;
import folki.dev.core.ports.ReportWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

public final class TextFileReportWriter implements ReportWriter {
    @Override
    public void write(Path file, String content) {
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            Files.writeString(file, content.endsWith("\n") ? content : content + "\n", StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new FileAccessError("Не удалось записать отчёт в " + file + ": " + e.getMessage());
        }
    }
}
