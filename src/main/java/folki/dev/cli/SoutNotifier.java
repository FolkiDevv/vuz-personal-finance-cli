package folki.dev.cli;

import folki.dev.core.Interaction;
import folki.dev.core.ports.Notifier;

public final class SoutNotifier implements Notifier {
    private static final String PREFIX = "[!] ";

    private final Interaction cliInteraction;

    public SoutNotifier(Interaction cliInteraction) {
        this.cliInteraction = cliInteraction;
    }

    @Override
    public void notify(String message) {
        cliInteraction.print(PREFIX + message);
    }
}
