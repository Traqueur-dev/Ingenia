package fr.traqueur.ingenia.internal.structure;

import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;

/** The smallest box around a structure, from its lowest block to its highest one. The positions start from the controller. */
public record Box(Pos min, Pos max) {

    private static final double GAP = 0.1;   // a particle inside a block cannot be seen
    private static final double STEP = 0.25;

    /** In blocks. */
    Vector size() {
        return new Vector(max.x() - min.x() + 1, max.y() - min.y() + 1, max.z() - min.z() + 1);
    }

    /** From the corner of the controller, like the coordinates of a block. */
    Vector center() {
        return size().multiply(0.5).add(new Vector(min.x(), min.y(), min.z()));
    }

    /**
     * Points along the twelve edges, just outside the blocks: each side shows four of them.
     *
     * @param most about how many points, which are further apart in a large box
     */
    public List<Vector> outline(int most) {
        Vector low = new Vector(min.x() - GAP, min.y() + GAP, min.z() - GAP);   // above the ground, not in it
        Vector high = new Vector(max.x() + 1 + GAP, max.y() + 1 + GAP, max.z() + 1 + GAP);
        Vector size = high.clone().subtract(low);
        double step = Math.max(STEP, 4 * (size.getX() + size.getY() + size.getZ()) / most);
        List<Vector> points = new ArrayList<>();
        for (Vector edge : List.of(new Vector(1, 0, 0), new Vector(0, 1, 0), new Vector(0, 0, 1))) {
            double length = size.dot(edge);
            int steps = (int) Math.ceil(length / step);
            for (Vector start : starts(edge)) {
                for (int i = 0; i <= steps; i++) {
                    points.add(start.clone().add(edge.clone().multiply((double) i / steps)).multiply(size).add(low));
                }
            }
        }
        return points;
    }

    /** The four corners where the edges of a direction start, as if the box had a size of 1. */
    private List<Vector> starts(Vector edge) {
        Vector one = edge.getX() == 1 ? new Vector(0, 1, 0) : new Vector(1, 0, 0);
        Vector other = edge.getZ() == 1 ? new Vector(0, 1, 0) : new Vector(0, 0, 1);
        return List.of(new Vector(), one, other, one.clone().add(other));
    }
}
