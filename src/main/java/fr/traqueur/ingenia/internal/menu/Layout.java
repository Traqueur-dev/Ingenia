package fr.traqueur.ingenia.internal.menu;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The slots of a menu, read from the rows of letters. */
public record Layout(List<Slot> slots) {

    public enum Kind {
        INPUT, OUTPUT, FUEL, NAMED, ARROW, DECOR, NOTHING;

        /** Can a player take an item from it? */
        public boolean holdsItems() {
            return this == INPUT || this == OUTPUT || this == FUEL || this == NAMED;
        }
    }

    /** The name is the role of the slot in the saved data, and is empty when it holds no item. */
    public record Slot(Kind kind, String name, char letter) {}

    public static Layout parse(List<String> rows, Set<Character> decor, Map<Character, String> named) {
        if (rows.isEmpty() || rows.size() > 6) {
            throw new IllegalArgumentException("layout: 1 to 6 rows are needed, not " + rows.size());
        }
        for (char letter : new char[]{'I', 'O', 'F', 'A', ' '}) {
            if (decor.contains(letter) || named.containsKey(letter)) {
                throw new IllegalArgumentException("layout: the letter '" + letter + "' is reserved");
            }
        }
        List<Slot> slots = new ArrayList<>();
        Map<String, Integer> counts = new HashMap<>();
        for (int row = 0; row < rows.size(); row++) {
            String letters = rows.get(row);
            if (letters.length() != 9) {
                throw new IllegalArgumentException(
                        "layout: row " + (row + 1) + " has " + letters.length() + " slots instead of 9");
            }
            for (char letter : letters.toCharArray()) {
                slots.add(switch (letter) {
                    case 'I' -> new Slot(Kind.INPUT, "input." + (counts.merge("input", 1, Integer::sum) - 1), letter);
                    case 'O' -> new Slot(Kind.OUTPUT, "output." + (counts.merge("output", 1, Integer::sum) - 1), letter);
                    case 'F' -> single(Kind.FUEL, "fuel", letter, counts);
                    case 'A' -> new Slot(Kind.ARROW, "", letter);
                    case ' ' -> new Slot(Kind.NOTHING, "", letter);
                    default -> {
                        if (named.containsKey(letter)) {
                            yield single(Kind.NAMED, name(named.get(letter)), letter, counts);
                        }
                        if (!decor.contains(letter)) {
                            throw new IllegalArgumentException("layout: nothing is given for the letter '" + letter + "'");
                        }
                        yield new Slot(Kind.DECOR, "", letter);
                    }
                });
            }
        }
        if (!counts.containsKey("output")) {
            throw new IllegalArgumentException("layout: at least one O is needed");
        }
        return new Layout(List.copyOf(slots));
    }

    private static String name(String name) {
        if (!name.matches("[a-z0-9_-]+") || Set.of("input", "output", "fuel").contains(name)) {
            throw new IllegalArgumentException("slot: the name '" + name + "' cannot be used");
        }
        return name;
    }

    private static Slot single(Kind kind, String name, char letter, Map<String, Integer> counts) {
        if (counts.merge(name, 1, Integer::sum) > 1) {
            throw new IllegalArgumentException("layout: there can be only one '" + name + "' slot");
        }
        return new Slot(kind, name, letter);
    }

    /** One per input. A machine without input has one too. */
    public int works() {
        return Math.max(1, positions(Kind.INPUT).size());
    }

    /** The position of each slot of a kind, from left to right and from top to bottom. */
    public List<Integer> positions(Kind kind) {
        List<Integer> positions = new ArrayList<>();
        for (int slot = 0; slot < slots.size(); slot++) {
            if (slots.get(slot).kind() == kind) {
                positions.add(slot);
            }
        }
        return positions;
    }
}
