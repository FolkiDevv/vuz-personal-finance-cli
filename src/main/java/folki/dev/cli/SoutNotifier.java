package folki.dev.cli;

import folki.dev.core.Interaction;
import folki.dev.core.ports.Notifier;
import java.util.ArrayList;
import java.util.List;

/**
 * Уведомления в консоль. Сервисы шлют уведомления посреди команды, а печатаются они после результата команды
 * ({@link #flush()}), чтобы сначала было видно «расход добавлен», а потом «бюджет превышен».
 */
public final class SoutNotifier implements Notifier {
    private static final String PREFIX = "[!] ";

    private final Interaction cliInteraction;
    private final List<String> pending = new ArrayList<>();

    public SoutNotifier(Interaction cliInteraction) {
        this.cliInteraction = cliInteraction;
    }

    @Override
    public synchronized void notify(String message) {
        pending.add(message);
    }

    public synchronized void flush() {
        for (String message : pending) {
            cliInteraction.print(PREFIX + message);
        }
        pending.clear();
    }
}
