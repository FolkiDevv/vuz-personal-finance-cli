package folki.dev.core.services;

import folki.dev.core.entities.User;
import folki.dev.core.ports.UserRepository;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.jspecify.annotations.Nullable;

final class InMemoryUserRepository implements UserRepository {
    private final Map<String, User> users = new LinkedHashMap<>();

    @Override
    public @Nullable User findByLogin(String login) {
        return users.get(login);
    }

    @Override
    public void save(User user) {
        users.put(user.login, user);
    }

    @Override
    public List<User> findAll() {
        return List.copyOf(users.values());
    }
}
