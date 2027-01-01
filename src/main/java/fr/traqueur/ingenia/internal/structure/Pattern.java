package fr.traqueur.ingenia.internal.structure;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** The letters around the controller, in the four directions. */
public record Pattern(List<Map<Pos, Character>> directions, int radius) {

    public static final char CONTROLLER = '@';
    private static final int MAX_RADIUS = 16;

    /** @param layers from bottom to top. In each one, the last row is the front */
    public static Pattern parse(List<List<String>> layers, Set<Character> letters) {
        if (letters.contains(CONTROLLER) || letters.contains(' ')) {
            throw new IllegalArgumentException("structure: '@' and the space are reserved");
        }
        int depth = layers.getFirst().size();
        int width = depth == 0 ? 0 : layers.getFirst().getFirst().length();
        Map<Pos, Character> found = new HashMap<>();
        List<Pos> controllers = new ArrayList<>();
        for (int y = 0; y < layers.size(); y++) {
            List<String> rows = layers.get(y);
            if (rows.size() != depth || rows.stream().anyMatch(row -> row.length() != width)) {
                throw new IllegalArgumentException("structure: layer " + (y + 1) + " is not as large as the first one");
            }
            for (int z = 0; z < depth; z++) {
                for (int x = 0; x < width; x++) {
                    char letter = rows.get(z).charAt(x);
                    if (letter == CONTROLLER) {
                        controllers.add(new Pos(x, y, z));
                    } else if (letters.contains(letter)) {
                        found.put(new Pos(x, y, z), letter);
                    } else if (letter != ' ') {
                        throw new IllegalArgumentException("structure: nothing is given for the letter '" + letter + "'");
                    }
                }
            }
        }
        if (controllers.size() != 1) {
            throw new IllegalArgumentException("structure: one @ is needed, for the machine itself, not " + controllers.size());
        }
        Pos center = controllers.getFirst();
        Map<Pos, Character> blocks = new HashMap<>();
        found.forEach((pos, letter) ->
                blocks.put(new Pos(pos.x() - center.x(), pos.y() - center.y(), pos.z() - center.z()), letter));
        return of(blocks);
    }

    /** The box around the controller and its blocks. */
    public Box box(int direction) {
        Pos min = new Pos(0, 0, 0);
        Pos max = min;
        for (Pos pos : directions.get(direction).keySet()) {
            min = new Pos(Math.min(min.x(), pos.x()), Math.min(min.y(), pos.y()), Math.min(min.z(), pos.z()));
            max = new Pos(Math.max(max.x(), pos.x()), Math.max(max.y(), pos.y()), Math.max(max.z(), pos.z()));
        }
        return new Box(min, max);
    }

    private static Pattern of(Map<Pos, Character> blocks) {
        int radius = blocks.keySet().stream().mapToInt(Pos::distance).max().orElse(0);
        if (radius > MAX_RADIUS) {
            throw new IllegalArgumentException("structure: a block is at more than " + MAX_RADIUS + " blocks of the @");
        }
        List<Map<Pos, Character>> directions = new ArrayList<>();
        Map<Pos, Character> current = blocks;
        for (int turns = 0; turns < 4; turns++) {
            directions.add(Map.copyOf(current));
            Map<Pos, Character> next = new HashMap<>();
            current.forEach((pos, letter) -> next.put(pos.turn(), letter));
            current = next;
        }
        return new Pattern(List.copyOf(directions), radius);
    }
}
