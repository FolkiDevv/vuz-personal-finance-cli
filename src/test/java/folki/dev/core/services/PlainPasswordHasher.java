package folki.dev.core.services;

import folki.dev.core.ports.PasswordHasher;

/** Быстрый «хешер» для тестов сервисов: настоящий PBKDF2 проверяется отдельно. */
final class PlainPasswordHasher implements PasswordHasher {
    @Override
    public String newSalt() {
        return "salt";
    }

    @Override
    public String hash(String password, String salt) {
        return salt + ":" + password;
    }
}
