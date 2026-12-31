package fr.traqueur.ingenia.internal.menu;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LayoutTest {

    private static Layout parse(String... rows) {
        return Layout.parse(Arrays.asList(rows), Set.of('#'), Map.of('B', "bottle"));
    }

    private static void refused(String message, String... rows) {
        String actual = assertThrows(IllegalArgumentException.class, () -> parse(rows)).getMessage();
        assertTrue(actual.contains(message), actual);
    }

    @Test
    void readsTheRolesInReadingOrder() {
        Layout layout = parse("#I#A#OO#I", "#F B  O##");
        assertEquals(List.of(1, 8), layout.positions(Layout.Kind.INPUT));
        assertEquals(List.of(5, 6, 15), layout.positions(Layout.Kind.OUTPUT));
        assertEquals("input.1", layout.slots().get(8).name());
        assertEquals("output.2", layout.slots().get(15).name());
        assertEquals("fuel", layout.slots().get(10).name());
        assertEquals("bottle", layout.slots().get(12).name());
        assertEquals(Layout.Kind.NOTHING, layout.slots().get(11).kind());
    }

    @Test
    void saysWhatIsWrong() {
        refused("1 to 6 rows");
        refused("row 2 has 8 slots instead of 9", "#I#A#OO##", "########");
        refused("nothing is given for the letter 'Z'", "#I#A#OOZ#");
        refused("at least one O", "#I#######");
        refused("only one 'fuel' slot", "#I#A#OOFF");
        refused("only one 'bottle' slot", "#I#A#OOBB");
    }

    @Test
    void aMachineWithoutInputHasOneWork() {
        assertEquals(1, parse("OOOOOOOOO").works());
        assertEquals(1, parse("#I#A#OO##").works());
        assertEquals(2, parse("#I#A#OO#I").works());
    }

    @Test
    void refusesReservedLettersAndNames() {
        List<String> rows = List.of("#I#A#OO##");
        assertThrows(IllegalArgumentException.class, () -> Layout.parse(rows, Set.of('#', 'I'), Map.of()));
        for (String name : List.of("fuel", "input", "Bottle", "a.b", "")) {
            assertThrows(IllegalArgumentException.class,
                    () -> Layout.parse(List.of("BI#A#OO##"), Set.of('#'), Map.of('B', name)), name);
        }
    }
}
