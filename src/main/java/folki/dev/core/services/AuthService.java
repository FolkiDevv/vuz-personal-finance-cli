package folki.dev.core.services;

import folki.dev.core.entities.User;
import folki.dev.core.exceptions.AuthenticationError;
import folki.dev.core.exceptions.UserAlreadyExistsError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.ports.PasswordHasher;
import folki.dev.core.ports.UserRepository;
import java.util.Locale;
import java.util.logging.Logger;
import java.util.regex.Pattern;
import org.jspecify.annotations.NonNull;

public final class AuthService {
    private static final Logger LOG = Logger.getLogger(AuthService.class.getName());
    private static final Pattern LOGIN = Pattern.compile("[a-z][a-z0-9_-]{2,31}");
    public static final int MAX_PASSWORD_LENGTH = 64;

    private final UserRepository users;
    private final PasswordHasher hasher;
    private final int minPasswordLength;

    public AuthService(UserRepository users, PasswordHasher hasher, int minPasswordLength) {
        this.users = users;
        this.hasher = hasher;
        this.minPasswordLength = minPasswordLength;
    }

    public @NonNull User register(@NonNull String rawLogin, @NonNull String password) {
        String login = normalizeLogin(rawLogin);
        validatePassword(password);
        if (users.findByLogin(login) != null) {
            throw new UserAlreadyExistsError("Логин «" + login + "» уже занят, выберите другой");
        }

        String salt = hasher.newSalt();
        User user = new User(login, hasher.hash(password, salt), salt);
        users.save(user);
        LOG.info("Зарегистрирован пользователь " + login);
        return user;
    }

    public @NonNull User login(@NonNull String rawLogin, @NonNull String password) {
        String login = normalizeLogin(rawLogin);
        User user = users.findByLogin(login);
        // одно и то же сообщение для неизвестного логина и неверного пароля: не подсказываем, какие логины заняты
        if (user == null || !hasher.matches(password, user.salt, user.passwordHash)) {
            LOG.warning("Неудачная попытка входа под логином " + login);
            throw new AuthenticationError("Неверный логин или пароль");
        }
        LOG.info("Пользователь " + login + " вошёл в систему");
        return user;
    }

    public boolean exists(@NonNull String rawLogin) {
        return users.findByLogin(normalizeLogin(rawLogin)) != null;
    }

    public static @NonNull String normalizeLogin(@NonNull String rawLogin) {
        String login = rawLogin.strip().toLowerCase(Locale.ROOT);
        if (login.isEmpty()) {
            throw new ValidationError("Логин не может быть пустым");
        }
        if (!LOGIN.matcher(login).matches()) {
            throw new ValidationError("Логин должен быть длиной от 3 до 32 символов, начинаться с латинской буквы и"
                    + " содержать только латинские буквы, цифры, _ и -");
        }
        return login;
    }

    private void validatePassword(@NonNull String password) {
        if (password.isBlank()) {
            throw new ValidationError("Пароль не может быть пустым");
        }
        if (password.length() < minPasswordLength) {
            throw new ValidationError("Пароль слишком короткий: нужно не меньше " + minPasswordLength + " символов");
        }
        if (password.length() > MAX_PASSWORD_LENGTH) {
            throw new ValidationError("Пароль слишком длинный: не больше " + MAX_PASSWORD_LENGTH + " символов");
        }
    }
}
