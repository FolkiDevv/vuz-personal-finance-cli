package folki.dev.core;

public abstract class Interaction {
    public abstract void print(String message);

    public void printPrompt(String prompt) {
        print(prompt);
    }

    public void printError(String message) {
        print("ОШИБКА: " + message);
    }

    /**
     * Читает следующую строку ввода.
     *
     * @throws java.util.NoSuchElementException если ввод закончился (Ctrl+D / конец файла)
     */
    public abstract String read();

    /** Чтение пароля. По умолчанию — обычная строка, консоль переопределяет и не показывает ввод. */
    public String readPassword() {
        return read();
    }

    public String askForString(String prompt) {
        printPrompt(prompt + ": ");
        return read().strip();
    }

    public String askForPassword(String prompt) {
        printPrompt(prompt + ": ");
        return readPassword();
    }

    public boolean askForBoolean(String prompt) {
        String input = askForString(prompt + " (y/N)");
        return input.equalsIgnoreCase("y") || input.equalsIgnoreCase("д");
    }
}
