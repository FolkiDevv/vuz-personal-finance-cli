package folki.dev.cli;

import folki.dev.core.Interaction;
import folki.dev.core.exceptions.AppException;
import java.util.NoSuchElementException;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.jspecify.annotations.NonNull;

public final class CliApp {
    private static final Logger LOG = Logger.getLogger(CliApp.class.getName());
    private static final String PROMPT = "> ";

    private static final String WELCOME = """
            Учёт личных финансов.
            Войдите (login <логин>) или зарегистрируйтесь (register <логин>). Список команд — help.""";

    private static final String HELP = """
            Команды:
              register [логин]     зарегистрироваться (пароль спросит отдельно)
              login [логин]        войти, кошелёк загрузится из файла
              logout               сохранить кошелёк и выйти из аккаунта
              whoami               показать текущего пользователя
              help                 эта справка
              exit                 сохранить данные и выйти
            """;

    private final Interaction intr;
    private final Session session;
    private final AuthCommands authCommands;

    public CliApp(Interaction intr, Session session, AuthCommands authCommands) {
        this.intr = intr;
        this.session = session;
        this.authCommands = authCommands;
    }

    public void mainCycle() {
        intr.print(WELCOME);
        try {
            while (handleLine()) {}
        } catch (NoSuchElementException e) {
            intr.print("");
        }
        saveSession();
        intr.print("До свидания!");
    }

    /** Сохраняет кошелёк текущего пользователя. Вызывается при выходе и из shutdown hook (Ctrl+C). */
    public void saveSession() {
        if (!session.isActive()) {
            return;
        }
        try {
            session.close();
            intr.print("Данные кошелька сохранены.");
        } catch (AppException e) {
            intr.printError(e.getMessage());
        }
    }

    private boolean handleLine() {
        intr.printPrompt(session.isActive() ? session.user().login + PROMPT : PROMPT);
        String line = intr.read();
        if (line.isBlank()) {
            return true;
        }

        try {
            return execute(Command.parse(line));
        } catch (AppException e) {
            intr.printError(e.getMessage());
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "Необработанная ошибка при выполнении команды: " + line, e);
            intr.printError("Внутренняя ошибка, подробности в логе. Попробуйте ещё раз.");
        }
        return true;
    }

    private boolean execute(@NonNull Command command) {
        switch (command.name()) {
            case "register" -> authCommands.register(command);
            case "login" -> authCommands.login(command);
            case "logout" -> authCommands.logout();
            case "whoami" -> authCommands.whoami();
            case "help" -> intr.print(HELP);
            case "exit", "quit" -> {
                return false;
            }
            default -> intr.printError("Неизвестная команда «" + command.name() + "», введите help");
        }
        return true;
    }
}
