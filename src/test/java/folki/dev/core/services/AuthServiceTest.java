package folki.dev.core.services;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import folki.dev.core.entities.User;
import folki.dev.core.exceptions.AuthenticationError;
import folki.dev.core.exceptions.UserAlreadyExistsError;
import folki.dev.core.exceptions.ValidationError;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class AuthServiceTest {
    private final InMemoryUserRepository users = new InMemoryUserRepository();
    private final AuthService auth = new AuthService(users, new PlainPasswordHasher(), 4);

    @Test
    void registersAndLogsInSeveralUsers() {
        auth.register("alice", "secret1");
        auth.register("bob", "secret2");

        assertEquals("alice", auth.login("alice", "secret1").login);
        assertEquals("bob", auth.login("bob", "secret2").login);
        assertEquals(2, users.findAll().size());
    }

    @Test
    void passwordIsNotStoredInPlainText() {
        User user = auth.register("alice", "secret1");

        assertNotEquals("secret1", user.passwordHash);
    }

    @Test
    void loginIsCaseInsensitive() {
        auth.register("Alice", "secret1");

        assertEquals("alice", auth.login("ALICE", "secret1").login);
    }

    @Test
    void duplicateLoginIsRejected() {
        auth.register("alice", "secret1");

        assertThrows(UserAlreadyExistsError.class, () -> auth.register("ALICE", "other"));
    }

    @Test
    void wrongPasswordAndUnknownUserGiveSameError() {
        auth.register("alice", "secret1");

        AuthenticationError wrongPassword = assertThrows(AuthenticationError.class, () -> auth.login("alice", "wrong"));
        AuthenticationError unknownUser = assertThrows(AuthenticationError.class, () -> auth.login("nobody", "x"));
        assertEquals(wrongPassword.getMessage(), unknownUser.getMessage());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "  ", "ab", "1alice", "алиса", "al ice", "a@b", "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa"})
    void rejectsInvalidLogins(String login) {
        assertThrows(ValidationError.class, () -> auth.register(login, "secret1"));
    }

    @Test
    void rejectsWeakPasswords() {
        assertThrows(ValidationError.class, () -> auth.register("alice", ""));
        assertThrows(ValidationError.class, () -> auth.register("alice", "   "));
        assertThrows(ValidationError.class, () -> auth.register("alice", "123"));
        assertThrows(ValidationError.class, () -> auth.register("alice", "x".repeat(65)));
        assertTrue(users.findAll().isEmpty());
    }
}
