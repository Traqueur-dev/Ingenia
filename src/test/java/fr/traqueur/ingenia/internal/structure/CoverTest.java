package fr.traqueur.ingenia.internal.structure;

import org.bukkit.NamespacedKey;
import org.bukkit.util.Vector;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CoverTest {

    private static final Cover COVER = new Cover(new NamespacedKey("example", "tower"), 2);

    /** Longer than wide, and the machine is not in the middle. */
    private static final Pattern PATTERN = Pattern.parse(List.of(List.of("CC", "CC", "CC", "@C")), Set.of('C'));

    /** The eight corners of the model, as the game places them, are those of the box. */
    @Test
    void theModelCoversTheStructureInEachDirection() {
        for (int direction = 0; direction < 4; direction++) {
            Box box = PATTERN.box(direction);
            Vector3f corner = new Vector3f(2, 1, 4).div(2 * 2)   // the corner of a model drawn at half its size
                    .mul(COVER.size(PATTERN.box(0))).rotate(COVER.rotation(direction)).absolute();
            Vector half = box.size().multiply(0.5).add(new Vector(0.01, 0.01, 0.01));
            assertEquals(0, half.distance(Vector.fromJOML(corner)), 1e-5, "direction " + direction);
        }
    }

    @Test
    void theFrontTurnsWithTheStructure() {
        for (int direction = 0; direction < 4; direction++) {
            Pos front = new Pos(0, 0, 1).turn(direction);
            Vector3f turned = new Vector3f(0, 0, 1).rotate(COVER.rotation(direction));
            assertEquals(0, turned.distance(front.x(), front.y(), front.z()), 1e-5, "direction " + direction);
        }
    }

    @Test
    void theCenterFollowsTheBox() {
        assertEquals(new Vector(1, 0.5, -1), PATTERN.box(0).center());
        assertEquals(new Vector(2, 0.5, 1), PATTERN.box(1).center());
    }

    @Test
    void aWrongScaleIsRefused() {
        for (double scale : List.of(0.0, -1.0, 65.0, Double.NaN)) {
            assertThrows(IllegalArgumentException.class, () -> new Cover(COVER.model(), scale));
        }
    }
}
