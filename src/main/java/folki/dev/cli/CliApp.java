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
            Аккаунт:
              register [логин]                     зарегистрироваться (пароль спросит отдельно)
              login [логин]                        войти, кошелёк загрузится из файла
              logout                               сохранить кошелёк и выйти из аккаунта
              whoami                               показать текущего пользователя

            Операции:
              income <сумма> <категория> [--desc описание] [--date ГГГГ-ММ-ДД]    добавить доход
              expense <сумма> <категория> [--desc описание] [--date ГГГГ-ММ-ДД]   добавить расход
              balance                              баланс, сумма доходов и расходов

            Отчёты (фильтры можно комбинировать, --out пишет отчёт в файл вместо терминала):
              stats [--from Д] [--to Д] [--categories "A,B"] [--out файл]
                                                   доходы, расходы, суммы по категориям, бюджеты и остаток
              history [--from Д] [--to Д] [--categories "A,B"] [--type income|expense] [--out файл]
                                                   список операций

            Категории и бюджеты:
              category add <название>              создать категорию
              category rename "<старое>" "<новое>" переименовать (операции и бюджет переносятся)
              category delete <название>           удалить категорию без операций
              categories                           список категорий с суммами
              budget set <категория> <сумма>       установить или изменить бюджет категории
              budget delete <категория>            удалить бюджет
              budgets                              бюджеты и оставшийся лимит

            Прочее:
              help                                 эта справка
              exit                                 сохранить данные и выйти

            Сумма — положительное число, до двух знаков после точки: 1500, 99.90, 99,90.
            Категорию с пробелами можно писать как есть или в кавычках. Новая категория создаётся автоматически.
            Даты — в формате ГГГГ-ММ-ДД, границы периода включаются.

            Примеры:
              income 20000 Зарплата --desc "аванс"
              expense 3000 Коммунальные услуги --date 2026-11-10
              budget set Еда 4000
              category rename "Коммунальные услуги" ЖКХ
              stats --from 2026-11-01 --to 2026-11-30 --categories "Еда,Такси"
              stats --out reports/november.txt
            """;

    private final Interaction intr;
    private final Session session;
    private final AuthCommands authCommands;
    private final OperationCommands operationCommands;
    private final BudgetCommands budgetCommands;
    private final ReportCommands reportCommands;

    public CliApp(
            Interaction intr,
            Session session,
            AuthCommands authCommands,
            OperationCommands operationCommands,
            BudgetCommands budgetCommands,
            ReportCommands reportCommands) {
        this.intr = intr;
        this.session = session;
        this.authCommands = authCommands;
        this.operationCommands = operationCommands;
        this.budgetCommands = budgetCommands;
        this.reportCommands = reportCommands;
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
            case "income" -> operationCommands.income(command);
            case "expense" -> operationCommands.expense(command);
            case "balance" -> operationCommands.balance();
            case "history" -> reportCommands.history(command);
            case "stats" -> reportCommands.stats(command);
            case "category" -> budgetCommands.category(command);
            case "categories" -> budgetCommands.categories();
            case "budget" -> budgetCommands.budget(command);
            case "budgets" -> budgetCommands.budgets();
            case "help" -> intr.print(HELP);
            case "exit", "quit" -> {
                return false;
            }
            default -> intr.printError("Неизвестная команда «" + command.name() + "», введите help");
        }
        return true;
    }
}
