package folki.dev.core.entities;

public final class User {
    public final String login;
    public final String passwordHash;
    public final String salt;

    public User(String login, String passwordHash, String salt) {
        this.login = login;
        this.passwordHash = passwordHash;
        this.salt = salt;
    }

    @Override
    public boolean equals(Object obj) {
        if (obj == null || getClass() != obj.getClass()) {
            return false;
        }
        return login.equals(((User) obj).login);
    }

    @Override
    public int hashCode() {
        return login.hashCode();
    }

    @Override
    public String toString() {
        return "User{" + "login='" + login + '\'' + '}';
    }
}
