package folki.dev.core.services;

import folki.dev.core.entities.User;
import folki.dev.core.entities.Wallet;
import folki.dev.core.ports.WalletRepository;
import org.jspecify.annotations.NonNull;

public final class WalletService {
    private final WalletRepository wallets;

    public WalletService(WalletRepository wallets) {
        this.wallets = wallets;
    }

    public @NonNull Wallet open(@NonNull User user) {
        return wallets.load(user.login);
    }

    public void save(@NonNull Wallet wallet) {
        wallets.save(wallet);
    }
}
