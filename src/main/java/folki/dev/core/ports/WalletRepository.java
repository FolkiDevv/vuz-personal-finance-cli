package folki.dev.core.ports;

import folki.dev.core.entities.Wallet;

/**
 * Хранилище кошельков. Кошельки живут в памяти, {@link #load} при первом обращении поднимает кошелёк из постоянного
 * хранилища (или создаёт пустой), {@link #save} записывает его обратно.
 */
public interface WalletRepository {
    Wallet load(String owner);

    void save(Wallet wallet);
}
