package fr.traqueur.ingenia.internal.structure;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatternTest {

    private static final Set<Character> LETTERS = Set.of('C', 'G');

    private static void refused(String message, List<List<String>> layers) {
        String actual = assertThrows(IllegalArgumentException.class, () -> Pattern.parse(layers, LETTERS)).getMessage();
        assertTrue(actual.contains(message), actual);
    }

    @Test
    void positionsStartFromTheController() {
        Pattern pattern = Pattern.parse(List.of(List.of("C "), List.of("G@")), LETTERS);
        assertEquals(Map.of(new Pos(-1, -1, 0), 'C', new Pos(-1, 0, 0), 'G'), pattern.directions().getFirst());
        assertEquals(1, pattern.radius());
    }

    @Test
    void itTurnsInFourDirections() {
        Pattern pattern = Pattern.parse(List.of(List.of("@C")), LETTERS);
        assertEquals(List.of(Map.of(new Pos(1, 0, 0), 'C'), Map.of(new Pos(0, 0, 1), 'C'),
                Map.of(new Pos(-1, 0, 0), 'C'), Map.of(new Pos(0, 0, -1), 'C')), pattern.directions());
    }

    @Test
    void mistakesAreExplained() {
        refused("one @ is needed", List.of(List.of("CCC")));
        refused("not 2", List.of(List.of("@@")));
        refused("the letter 'X'", List.of(List.of("@X")));
        refused("layer 2", List.of(List.of("C@"), List.of("CCC")));
        refused("layer 2", List.of(List.of("C@"), List.of("CC", "CC")));
        refused("more than 16", List.of(List.of("@" + " ".repeat(16) + "C")));
        assertThrows(IllegalArgumentException.class, () -> Pattern.parse(List.of(List.of("@")), Set.of('@')));
    }
}
