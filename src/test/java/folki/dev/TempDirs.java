package folki.dev;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Временная папка для тестов, которые много пишут на диск. На Windows антивирус может ненадолго держать только что
 * записанный файл, и удаление папки сразу после теста падает с DirectoryNotEmptyException — поэтому удаляем с
 * несколькими попытками, а не через {@code @TempDir}.
 */
public final class TempDirs {
    private static final int ATTEMPTS = 20;
    private static final long DELAY_MILLIS = 50;

    private TempDirs() {}

    public static Path create() throws IOException {
        return Files.createTempDirectory("finance-test-");
    }

    public static void delete(Path dir) throws IOException, InterruptedException {
        for (int attempt = 1; ; attempt++) {
            try {
                deleteTree(dir);
                return;
            } catch (IOException e) {
                if (attempt >= ATTEMPTS) {
                    throw e;
                }
                Thread.sleep(DELAY_MILLIS);
            }
        }
    }

    private static void deleteTree(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        List<Path> paths;
        try (Stream<Path> walk = Files.walk(dir)) {
            paths = walk.sorted(Comparator.reverseOrder()).toList();
        }
        for (Path path : paths) {
            Files.deleteIfExists(path);
        }
    }
}
