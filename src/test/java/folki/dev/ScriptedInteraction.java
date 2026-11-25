package folki.dev;

import folki.dev.core.Interaction;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.NoSuchElementException;

/** Ввод из заранее заданных строк, вывод — в список. Когда строки кончаются, ведёт себя как Ctrl+D. */
public final class ScriptedInteraction extends Interaction {
    private final Deque<String> input = new ArrayDeque<>();
    private final List<String> output = new ArrayList<>();

    public ScriptedInteraction(String... lines) {
        input.addAll(List.of(lines));
    }

    @Override
    public void print(String message) {
        output.add(message);
    }

    @Override
    public String read() {
        String line = input.poll();
        if (line == null) {
            throw new NoSuchElementException("ввод закончился");
        }
        return line;
    }

    public String output() {
        return String.join("\n", output);
    }
}
