package folki.dev.core.ports;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

public interface PasswordHasher {
    String newSalt();

    String hash(String password, String salt);

    default boolean matches(String password, String salt, String expectedHash) {
        byte[] actual = hash(password, salt).getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(actual, expectedHash.getBytes(StandardCharsets.UTF_8));
    }
}
