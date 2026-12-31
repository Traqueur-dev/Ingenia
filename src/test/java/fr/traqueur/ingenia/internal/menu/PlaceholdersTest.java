package fr.traqueur.ingenia.internal.menu;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlaceholdersTest {

    private static final List<String> BAR = List.of("a", "b", "c", "$1");

    private static String fill(String text, double... progress) {
        int[] left = new int[progress.length];
        for (int input = 0; input < left.length; input++) {
            left[input] = (int) (200 * (1 - progress[input]));
        }
        return Placeholders.fill(text, BAR, new Placeholders.Values(progress, left, 1590));
    }

    @Test
    void showsTheMostAdvancedInputByDefault() {
        assertEquals("70 % 3 s", fill("%progress% % %time-left% s", 0.1, 0.7, 0.3));
        assertEquals("10/30", fill("%progress-1%/%progress-3%", 0.1, 0.7, 0.3));
        assertEquals("80 s", fill("%fuel% s", 0));
    }

    @Test
    void choosesTheImageOfTheBar() {
        assertEquals("a", fill("%progress-bar%", 0));
        assertEquals("b", fill("%progress-bar%", 0.25));
        assertEquals("$1", fill("%progress-bar%", 1));
        assertEquals("c", fill("%progress-bar-2%", 0, 0.5));
    }

    @Test
    void leavesTheRest() {
        assertEquals("100% %other%", fill("100% %other%", 0.5));
        assertFalse(Placeholders.areIn("<gold>Incubator"));
        assertTrue(Placeholders.areIn("%progress%"));
    }

    @Test
    void refusesAnInputOrABarThatDoesNotExist() {
        assertDoesNotThrow(() -> Placeholders.check("%progress-2% %progress-bar%", 2, BAR));
        assertThrows(IllegalArgumentException.class, () -> Placeholders.check("%progress-3%", 2, BAR));
        assertThrows(IllegalArgumentException.class, () -> Placeholders.check("%progress-0%", 2, BAR));
        assertThrows(IllegalArgumentException.class, () -> Placeholders.check("%progress-99999999999%", 2, BAR));
        assertThrows(IllegalArgumentException.class, () -> Placeholders.check("%progress-bar%", 2, List.of()));
    }
}
