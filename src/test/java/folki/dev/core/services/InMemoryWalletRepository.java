package folki.dev.core.services;

import folki.dev.core.entities.Wallet;
import folki.dev.core.ports.WalletRepository;
import java.util.HashMap;
import java.util.Map;

final class InMemoryWalletRepository implements WalletRepository {
    private final Map<String, Wallet> wallets = new HashMap<>();
    int saves;

    @Override
    public Wallet load(String owner) {
        return wallets.computeIfAbsent(owner, Wallet::new);
    }

    @Override
    public void save(Wallet wallet) {
        wallets.put(wallet.owner(), wallet);
        saves++;
    }
}
