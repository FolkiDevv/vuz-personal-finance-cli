package folki.dev.infra.security;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class Pbkdf2PasswordHasherTest {
    private final Pbkdf2PasswordHasher hasher = new Pbkdf2PasswordHasher(1_000);

    @Test
    void matchesOnlyCorrectPassword() {
        String salt = hasher.newSalt();
        String hash = hasher.hash("secret", salt);

        assertTrue(hasher.matches("secret", salt, hash));
        assertFalse(hasher.matches("Secret", salt, hash));
    }

    @Test
    void samePasswordWithDifferentSaltsGivesDifferentHashes() {
        String first = hasher.hash("secret", hasher.newSalt());
        String second = hasher.hash("secret", hasher.newSalt());

        assertNotEquals(first, second);
    }

    @Test
    void rejectsNonPositiveIterations() {
        assertThrows(IllegalArgumentException.class, () -> new Pbkdf2PasswordHasher(0));
    }
}
