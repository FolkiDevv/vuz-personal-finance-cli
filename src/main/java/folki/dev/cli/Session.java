package folki.dev.cli;

import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import folki.dev.core.exceptions.NotAuthorizedError;
import folki.dev.core.services.WalletService;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;

/** Текущий авторизованный пользователь и его кошелёк. */
public final class Session {
    private static final String LOGIN_HINT =
            "Сначала войдите: login <логин>, или зарегистрируйтесь: register <логин>";

    private final WalletService walletService;
    private @Nullable User user;
    private @Nullable Wallet wallet;

    public Session(WalletService walletService) {
        this.walletService = walletService;
    }

    public synchronized boolean isActive() {
        return user != null;
    }

    /** Открывает сессию пользователя: предыдущая сессия сохраняется и закрывается, кошелёк грузится из файла. */
    public synchronized void start(@NonNull User newUser) {
        close();
        wallet = walletService.open(newUser);
        user = newUser;
    }

    public synchronized @NonNull User user() {
        User current = user;
        if (current == null) {
            throw new NotAuthorizedError(LOGIN_HINT);
        }
        return current;
    }

    public synchronized @NonNull Wallet wallet() {
        Wallet current = wallet;
        if (current == null) {
            throw new NotAuthorizedError(LOGIN_HINT);
        }
        return current;
    }

    /** Сохраняет кошелёк в файл и закрывает сессию. Если сессии нет, ничего не делает. */
    public synchronized void close() {
        Wallet current = wallet;
        if (current != null) {
            walletService.save(current);
        }
        user = null;
        wallet = null;
    }
}
