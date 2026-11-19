package folki.dev.core.ports;

/** Канал уведомлений для пользователя: превышение бюджета, перерасход и т.п. */
@FunctionalInterface
public interface Notifier {
    void notify(String message);
}
