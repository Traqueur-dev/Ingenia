package fr.traqueur.ingenia.api;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class JobTest {

    @Test
    void aWorkCanLeaveItsInput() {
        assertDoesNotThrow(() -> new Job(0, 1, machine -> List.of()));
    }

    @Test
    void aWorkNeedsADurationAndCannotGiveItsInputBack() {
        assertThrows(IllegalArgumentException.class, () -> new Job(1, 0, machine -> List.of()));
        assertThrows(IllegalArgumentException.class, () -> new Job(-1, 1, machine -> List.of()));
    }
}
