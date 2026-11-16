package folki.dev.core.entities;

public enum OperationType {
    INCOME("доход"),
    EXPENSE("расход");

    public final String title;

    OperationType(String title) {
        this.title = title;
    }
}
