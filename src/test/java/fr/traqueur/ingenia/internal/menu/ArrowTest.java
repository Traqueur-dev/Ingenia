package fr.traqueur.ingenia.internal.menu;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ArrowTest {

    @Test
    void theStepsShareTheProgress() {
        List<String> steps = List.of("empty", "half", "full");
        assertEquals("empty", Arrow.step(steps, 0));
        assertEquals("empty", Arrow.step(steps, 33));
        assertEquals("half", Arrow.step(steps, 34));
        assertEquals("full", Arrow.step(steps, 67));
        assertEquals("full", Arrow.step(steps, 100));
    }

    @Test
    void oneStepIsAlwaysShown() {
        assertEquals("only", Arrow.step(List.of("only"), 0));
        assertEquals("only", Arrow.step(List.of("only"), 100));
    }
}
