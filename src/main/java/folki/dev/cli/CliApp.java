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
              register [логин]                    регистрация (пароль спросит отдельно, ввод скрыт)
              login [логин]                       вход, кошелёк загружается из файла
              logout                              сохранить кошелёк и выйти из аккаунта
              whoami                              текущий пользователь

            Операции:
              income <сумма> <категория> [--desc описание] [--date ГГГГ-ММ-ДД]
                                                  добавить доход
              expense <сумма> <категория> [--desc описание] [--date ГГГГ-ММ-ДД]
                                                  добавить расход
              transfer <логин> <сумма> [--desc описание]
                                                  перевод другому пользователю: у вас расход, у него доход
              balance                             баланс, всего доходов и расходов

            Категории и бюджеты:
              categories                          категории с суммами доходов, расходов и бюджетом
              category add <название>             создать категорию
              category rename "<старое>" "<новое>"
                                                  переименовать, операции и бюджет переносятся
              category delete <название>          удалить категорию (только без операций)
              budgets                             бюджеты, потрачено, оставшийся лимит
              budget set <категория> <сумма>      установить или изменить бюджет
              budget delete <категория>           удалить бюджет

            Отчёты (фильтры можно комбинировать; --out пишет отчёт в файл, а не в терминал):
              stats [--from ГГГГ-ММ-ДД] [--to ГГГГ-ММ-ДД] [--categories "Еда,Такси"] [--out файл]
                                                  доходы и расходы всего и по категориям, бюджеты и остаток
              history [--from ...] [--to ...] [--categories ...] [--type income|expense] [--out файл]
                                                  список операций
              alerts                              предупреждения: бюджеты, перерасход, нулевой баланс

            Экспорт и импорт:
              export <файл.csv|файл.json>         CSV — операции, JSON — полный снимок с бюджетами
              import <файл.csv|файл.json>         добавить данные из файла, повторы пропускаются

            Прочее:
              help                                эта справка
              exit                                сохранить данные и выйти (конец ввода и Ctrl+C тоже сохраняют)

            Сумма — положительное число, до двух знаков после точки: 1500, 99.90 или 99,90.
            Категорию с пробелами можно писать как есть или в кавычках. Новая категория создаётся автоматически,
            регистр букв не важен: «еда» и «Еда» — одна категория. Даты — ГГГГ-ММ-ДД, границы периода включаются.

            Примеры:
              income 20000 Зарплата --desc "аванс"
              expense 3000 Коммунальные услуги --date 2026-11-10
              budget set Еда 4000
              transfer bob 1500 --desc "за билеты"
              category rename "Коммунальные услуги" ЖКХ
              stats --from 2026-11-01 --to 2026-11-30 --categories "Еда,Такси"
              stats --out reports/november.txt
              export backup.json
            """;

    private final Interaction intr;
    private final Session session;
    private final SoutNotifier notifier;
    private final AuthCommands auth;
    private final OperationCommands operations;
    private final BudgetCommands budgets;
    private final ReportCommands reports;
    private final ExchangeCommands exchange;

    public CliApp(Interaction intr, Session session, SoutNotifier notifier, CliCommands commands) {
        this.intr = intr;
        this.session = session;
        this.notifier = notifier;
        this.auth = commands.auth();
        this.operations = commands.operations();
        this.budgets = commands.budgets();
        this.reports = commands.reports();
        this.exchange = commands.exchange();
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
        } finally {
            notifier.flush();
        }
        return true;
    }

    private boolean execute(@NonNull Command command) {
        switch (command.name()) {
            case "register" -> auth.register(command);
            case "login" -> auth.login(command);
            case "logout" -> auth.logout();
            case "whoami" -> auth.whoami();
            case "income" -> operations.income(command);
            case "expense" -> operations.expense(command);
            case "transfer" -> operations.transfer(command);
            case "balance" -> operations.balance();
            case "history" -> reports.history(command);
            case "stats" -> reports.stats(command);
            case "category" -> budgets.category(command);
            case "categories" -> budgets.categories();
            case "budget" -> budgets.budget(command);
            case "budgets" -> budgets.budgets();
            case "alerts" -> reports.alerts();
            case "export" -> exchange.exportWallet(command);
            case "import" -> exchange.importWallet(command);
            case "help" -> intr.print(HELP);
            case "exit", "quit" -> {
                return false;
            }
            default -> intr.printError("Неизвестная команда «" + command.name() + "», введите help");
        }
        return true;
    }
}
