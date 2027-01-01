package fr.traqueur.ingenia.internal.structure;

import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Transformation;
import org.bukkit.util.Vector;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;

/**
 * One model over a whole structure. The blocks stay behind it, and still get the clicks.
 *
 * @param model its item model, whose north is the front of the structure
 * @param scale how many blocks of the world one block of the model covers: a model has three blocks at most on each side
 */
public record Cover(NamespacedKey model, double scale) {

    private static final double GAP = 0.01;   // on each side, otherwise the blocks and the model flicker
    private static final float VIEW_RANGE = 2;   // 128 blocks with the default settings of the client

    public Cover {
        if (!(scale > 0 && scale <= 64)) {
            throw new IllegalArgumentException("structure: the scale of the model must be more than 0, and 64 at most");
        }
    }

    /** The block whose light is the one of the model: a free one around the structure, the front first. */
    public Block light(Block controller, Pattern pattern, int direction) {
        Box box = pattern.box(0);
        for (Pos pos : List.of(new Pos(0, 0, box.max().z() + 1), new Pos(0, box.max().y() + 1, 0),
                new Pos(box.min().x() - 1, 0, 0), new Pos(box.max().x() + 1, 0, 0), new Pos(0, 0, box.min().z() - 1))) {
            Pos turned = pos.turn(direction);
            Block block = controller.getRelative(turned.x(), turned.y(), turned.z());
            if (block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4) && !block.getType().isOccluding()) {
                return block;
            }
        }
        return controller;   // nobody can see it
    }

    public ItemDisplay show(Block controller, Pattern pattern, int direction, Block light) {
        Location at = light.getLocation().toCenterLocation();
        Vector center = controller.getLocation().toVector().add(pattern.box(direction).center());
        Transformation transformation = new Transformation(center.subtract(at.toVector()).toVector3f(),
                rotation(direction), size(pattern.box(0)), new Quaternionf());
        return light.getWorld().spawn(at, ItemDisplay.class, display -> {
            display.setPersistent(false);   // nothing stays after a crash
            ItemStack item = ItemStack.of(Material.PAPER);
            item.editMeta(meta -> meta.setItemModel(model));
            display.setItemStack(item);
            display.setViewRange(VIEW_RANGE);
            display.setTransformation(transformation);
        });
    }

    /** The structure turns like a clock seen from above, and a positive angle turns the other way. */
    Quaternionf rotation(int direction) {
        return new Quaternionf().rotateY((float) Math.toRadians(-90 * direction));
    }

    /** Before the rotation: the sides are those of the first direction. */
    Vector3f size(Box box) {
        Vector size = box.size();
        return size.clone().add(new Vector(2 * GAP, 2 * GAP, 2 * GAP)).divide(size).multiply(scale).toVector3f();
    }
}
