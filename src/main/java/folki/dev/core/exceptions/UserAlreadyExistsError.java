package folki.dev.core.exceptions;

public final class UserAlreadyExistsError extends AppException {
    public UserAlreadyExistsError(String message) {
        super(message);
    }
}
