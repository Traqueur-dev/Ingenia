package fr.traqueur.ingenia.internal.machine;

import org.bukkit.block.Block;
import org.bukkit.entity.Display;
import org.bukkit.entity.Entity;
import org.bukkit.entity.ItemDisplay;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.util.Transformation;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Shows the missing blocks of a structure to one player, for a few seconds. */
final class Ghosts {

    private static final int TICKS = 100;

    private record Shown(long until, List<Entity> entities) {}

    private final Map<UUID, Shown> shown = new HashMap<>();
    private final Plugin plugin;

    Ghosts(Plugin plugin) {
        this.plugin = plugin;
    }

    void show(Player player, Map<Block, ItemStack> blocks, long now) {
        List<Entity> entities = new ArrayList<>();
        blocks.forEach((block, item) -> {
            if (block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                entities.add(block.getWorld().spawn(block.getLocation().toCenterLocation(), ItemDisplay.class, ghost -> {
                    ghost.setVisibleByDefault(false);
                    ghost.setPersistent(false);
                    ghost.setItemStack(item);
                    ghost.setGlowing(true);   // seen through a wrong block
                    ghost.setBrightness(new Display.Brightness(15, 15));
                    ghost.setTransformation(new Transformation(
                            new Vector3f(), new Quaternionf(), new Vector3f(0.5F), new Quaternionf()));
                }));
            }
        });
        entities.forEach(entity -> player.showEntity(plugin, entity));
        Shown before = shown.put(player.getUniqueId(), new Shown(now + TICKS, entities));
        if (before != null) {
            before.entities().forEach(Entity::remove);
        }
    }

    void tick(long now) {
        shown.values().removeIf(ghosts -> {
            if (ghosts.until() > now) {
                return false;
            }
            ghosts.entities().forEach(Entity::remove);
            return true;
        });
    }

    void close() {
        shown.values().forEach(ghosts -> ghosts.entities().forEach(Entity::remove));
        shown.clear();
    }
}
