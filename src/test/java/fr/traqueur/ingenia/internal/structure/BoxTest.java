package fr.traqueur.ingenia.internal.structure;

import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BoxTest {

    /** Like the centrifuges of MoreBees: the machine is in the middle of the front, in the second row. */
    private static final List<List<String>> LAYERS = List.of(List.of("CCC", "CCC", "CCC"), List.of("CCC", "C C", "C@C"),
            List.of("CCC", "C C", "CCC"), List.of("CCC", "CCC", "CCC"));

    @Test
    void itTurnsWithTheStructure() {
        Pattern pattern = Pattern.parse(LAYERS, Set.of('C'));
        assertEquals(new Box(new Pos(-1, -1, -2), new Pos(1, 2, 0)), pattern.box(0));
        assertEquals(new Box(new Pos(0, -1, -1), new Pos(2, 2, 1)), pattern.box(1));
        assertEquals(new Box(new Pos(-1, -1, 0), new Pos(1, 2, 2)), pattern.box(2));
        assertEquals(new Box(new Pos(-2, -1, -1), new Pos(0, 2, 1)), pattern.box(3));
    }

    @Test
    void theMachineIsInside() {
        assertEquals(new Box(new Pos(0, 0, 0), new Pos(2, 0, 0)), Pattern.parse(List.of(List.of("@ C")), Set.of('C')).box(0));
    }

    @Test
    void theOutlineIsOnTheEdges() {
        List<Vector> points = new Box(new Pos(-1, -1, -2), new Pos(1, 2, 0)).outline(200);
        for (Vector point : points) {
            int onSides = (isOn(point.getX(), -1.1, 2.1) ? 1 : 0) + (isOn(point.getY(), -0.9, 3.1) ? 1 : 0)
                    + (isOn(point.getZ(), -2.1, 1.1) ? 1 : 0);
            assertTrue(onSides >= 2, point + " is not on an edge");
        }
        for (double x : List.of(-1.1, 2.1)) {
            for (double y : List.of(-0.9, 3.1)) {
                for (double z : List.of(-2.1, 1.1)) {
                    assertEquals(3, points.stream().filter(point -> point.distance(new Vector(x, y, z)) < 1e-6).count());
                }
            }
        }
    }

    @Test
    void aLargeOneHasNoMorePoints() {
        int points = new Box(new Pos(-16, -16, -16), new Pos(16, 16, 16)).outline(200).size();
        assertTrue(points > 150 && points <= 224, points + " points");   // at most two more for each edge
    }

    private static boolean isOn(double value, double low, double high) {
        assertTrue(value > low - 1e-6 && value < high + 1e-6, value + " is outside");
        return Math.abs(value - low) < 1e-6 || Math.abs(value - high) < 1e-6;
    }
}
