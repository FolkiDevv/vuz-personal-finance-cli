package folki.dev.cli;

import folki.dev.core.Interaction;
import folki.dev.core.MoneyFormat;
import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.UserAlreadyExistsError;
import folki.dev.core.exceptions.ValidationError;
import folki.dev.core.services.AlertService;
import folki.dev.core.services.AuthService;
import java.util.List;
import java.util.Set;
import org.jspecify.annotations.NonNull;

/** Команды register, login, logout, whoami. */
public final class AuthCommands {
    static final String REGISTER_USAGE = "register [логин]";
    static final String LOGIN_USAGE = "login [логин]";

    private final Interaction intr;
    private final Session session;
    private final AuthService authService;
    private final AlertService alerts;

    public AuthCommands(Interaction intr, Session session, AuthService authService, AlertService alerts) {
        this.intr = intr;
        this.session = session;
        this.authService = authService;
        this.alerts = alerts;
    }

    void register(@NonNull Command command) {
        command.allowOnly(Set.of(), REGISTER_USAGE);
        command.expectArgs(0, 1, REGISTER_USAGE);
        String login = askLogin(command);
        // проверяем логин до ввода пароля, чтобы не заставлять вводить пароль зря
        if (authService.exists(login)) {
            throw new UserAlreadyExistsError("Логин «" + AuthService.normalizeLogin(login) + "» уже занят");
        }
        String password = intr.askForPassword("Пароль");
        String repeat = intr.askForPassword("Повторите пароль");
        if (!password.equals(repeat)) {
            throw new ValidationError("Пароли не совпадают, попробуйте ещё раз");
        }

        User user = authService.register(login, password);
        session.start(user);
        intr.print("Пользователь " + user.login + " зарегистрирован, вы вошли в систему.");
        intr.print("Добавьте первую операцию: income 50000 Зарплата, или посмотрите help");
    }

    void login(@NonNull Command command) {
        command.allowOnly(Set.of(), LOGIN_USAGE);
        command.expectArgs(0, 1, LOGIN_USAGE);
        String login = askLogin(command);
        String password = intr.askForPassword("Пароль");

        User user = authService.login(login, password);
        session.start(user);
        Wallet wallet = session.wallet();
        intr.print("Добро пожаловать, " + user.login + "! Баланс: " + MoneyFormat.format(wallet.balance())
                + ", операций в кошельке: " + wallet.operations().size());
        List<String> warnings = alerts.currentWarnings(wallet);
        if (!warnings.isEmpty()) {
            intr.print("Обратите внимание:");
            warnings.forEach(warning -> intr.print(SoutNotifier.PREFIX + warning));
        }
    }

    void logout() {
        if (!session.isActive()) {
            intr.print("Вы не вошли в систему");
            return;
        }
        String login = session.user().login;
        session.close();
        intr.print("Кошелёк сохранён, вы вышли из аккаунта " + login);
    }

    void whoami() {
        if (session.isActive()) {
            intr.print("Вы вошли как " + session.user().login);
        } else {
            intr.print("Вы не вошли в систему");
        }
    }

    private @NonNull String askLogin(@NonNull Command command) {
        String login = command.arg(0);
        if (login == null) {
            login = intr.askForString("Логин");
        }
        return AuthService.normalizeLogin(login);
    }
}
