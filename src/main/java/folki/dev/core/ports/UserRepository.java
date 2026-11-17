package folki.dev.core.ports;

import folki.dev.core.entities.User;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Хранилище учётных записей. Логин передаётся уже нормализованным (в нижнем регистре). */
public interface UserRepository {
    @Nullable
    User findByLogin(String login);

    void save(User user);

    List<User> findAll();
}
