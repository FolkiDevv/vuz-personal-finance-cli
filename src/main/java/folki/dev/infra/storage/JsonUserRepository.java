package folki.dev.infra.storage;

import folki.dev.core.entities.User;
import folki.dev.core.exceptions.FailToLoadStorageError;
import folki.dev.core.exceptions.FailToSaveStorageError;
import folki.dev.core.ports.UserRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

public final class JsonUserRepository implements UserRepository {
    private static final Logger LOG = Logger.getLogger(JsonUserRepository.class.getName());

    private final Path file;
    private final Map<String, User> users = new LinkedHashMap<>();

    private record UserJson(String login, String passwordHash, String salt) {}

    private record FileData(List<UserJson> users) {}

    public JsonUserRepository(Path file) {
        this.file = file;
    }

    public static @NonNull JsonUserRepository load(@NonNull Path file) throws FailToLoadStorageError {
        JsonUserRepository repository = new JsonUserRepository(file);
        if (!Files.isRegularFile(file)) {
            return repository;
        }
        try {
            FileData data = JsonFiles.read(file, FileData.class);
            if (data == null || data.users() == null) {
                return repository;
            }
            for (UserJson json : data.users()) {
                if (json == null || json.login() == null || json.passwordHash() == null || json.salt() == null) {
                    throw new IllegalArgumentException("неполная запись пользователя");
                }
                repository.users.put(json.login(), new User(json.login(), json.passwordHash(), json.salt()));
            }
        } catch (IOException | RuntimeException e) {
            LOG.log(Level.WARNING, "Ошибка загрузки " + file, e);
            throw new FailToLoadStorageError("Не удалось загрузить пользователей из " + file.toAbsolutePath() + ": "
                    + JsonFiles.describeReadError(e) + ". Исправьте файл или восстановите его из резервной копии");
        }
        return repository;
    }

    @Override
    public @Nullable User findByLogin(String login) {
        return users.get(login);
    }

    @Override
    public void save(User user) {
        users.put(user.login, user);
        List<UserJson> data = users.values().stream()
                .map(u -> new UserJson(u.login, u.passwordHash, u.salt))
                .toList();
        try {
            JsonFiles.writeAtomically(file, new FileData(data));
        } catch (IOException e) {
            throw new FailToSaveStorageError("Не удалось сохранить пользователей в " + file + ": " + e.getMessage());
        }
    }

    @Override
    public List<User> findAll() {
        return List.copyOf(users.values());
    }
}
