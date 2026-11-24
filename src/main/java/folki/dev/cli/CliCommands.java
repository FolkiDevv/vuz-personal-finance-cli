package folki.dev.cli;

/** Группы команд CLI, чтобы не тащить каждую группу отдельным параметром конструктора {@link CliApp}. */
public record CliCommands(
        AuthCommands auth,
        OperationCommands operations,
        BudgetCommands budgets,
        ReportCommands reports,
        ExchangeCommands exchange) {}
