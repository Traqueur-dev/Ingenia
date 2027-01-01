package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.internal.structure.Cover;
import fr.traqueur.ingenia.internal.structure.Pos;
import fr.traqueur.ingenia.internal.structure.Structure;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.entity.Entity;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Which machines hold which wall. Neighbours can share a wall. */
public final class Structures {

    /** Not complete yet, or no longer. */
    public static final int NONE = -1;

    /** The entity of a cover, and the block that gives its light. */
    private record Shown(Block light, Entity entity) {}

    private final Map<Block, List<PlacedMachine>> owners = new HashMap<>();
    private final Map<PlacedMachine, Set<Block>> walls = new HashMap<>();
    private final Map<PlacedMachine, Shown> covers = new HashMap<>();
    private final Set<PlacedMachine> incomplete = new HashSet<>();
    private final Predicate<Block> isController;

    /** @param isController true for the block of any machine, working or not: it cannot be a wall */
    public Structures(Predicate<Block> isController) {
        this.isController = isController;
    }

    /** The complete machine that this wall leads to: the nearest one, and always the same when two are as near. */
    public @Nullable PlacedMachine owner(Block wall) {
        return owners.getOrDefault(wall, List.of()).stream()
                .min(Comparator.<PlacedMachine>comparingInt(machine -> distance(machine.block(), wall))
                        .thenComparingInt(machine -> machine.block().getX())
                        .thenComparingInt(machine -> machine.block().getY())
                        .thenComparingInt(machine -> machine.block().getZ()))
                .orElse(null);
    }

    private static int distance(Block a, Block b) {
        int x = a.getX() - b.getX();
        int y = a.getY() - b.getY();
        int z = a.getZ() - b.getZ();
        return x * x + y * y + z * z;
    }

    /**
     * Looks at the world again. True when the machine can work.
     *
     * @param built true when a block has changed here, or when a player asks: if it is now complete, it is shown
     */
    boolean check(PlacedMachine machine, boolean built) {
        Structure structure = machine.blueprint().structure();
        if (structure == null) {
            return true;
        }
        int direction = find(machine, structure);
        if (direction == NONE) {
            free(machine);
            incomplete.add(machine);
        } else {
            Set<Block> blocks = blocks(machine, structure, direction).keySet();
            if (!blocks.equals(walls.get(machine))) {
                free(machine);
                walls.put(machine, blocks);
                blocks.forEach(block -> owners.computeIfAbsent(block, wall -> new ArrayList<>()).add(machine));
            }
            incomplete.remove(machine);
            cover(machine, structure, direction);
        }
        boolean completed = machine.direction() == NONE && direction != NONE;
        machine.setDirection(direction);
        if (completed && built) {
            structure.celebrate(machine.block(), direction);
        }
        return direction != NONE;
    }

    /** Shows the model of the structure, again if something has removed it or put a block on its light. */
    private void cover(PlacedMachine machine, Structure structure, int direction) {
        Cover cover = structure.cover();
        if (cover == null) {
            return;
        }
        Block light = cover.light(machine.block(), structure.pattern(), direction);
        Shown shown = covers.get(machine);
        if (shown == null || !shown.entity().isValid() || !shown.light().equals(light)) {
            uncover(machine);
            covers.put(machine, new Shown(light, cover.show(machine.block(), structure.pattern(), direction, light)));
        }
    }

    private void uncover(PlacedMachine machine) {
        Shown shown = covers.remove(machine);
        if (shown != null) {
            shown.entity().remove();
        }
    }

    private int find(PlacedMachine machine, Structure structure) {
        if (machine.direction() != NONE && isComplete(machine, structure, machine.direction())) {
            return machine.direction();   // it does not turn without a reason
        }
        for (int direction = 0; direction < 4; direction++) {
            if (isComplete(machine, structure, direction)) {
                return direction;
            }
        }
        return NONE;
    }

    private boolean isComplete(PlacedMachine machine, Structure structure, int direction) {
        for (var wall : blocks(machine, structure, direction).entrySet()) {
            if (!isRight(machine, structure, direction, wall.getKey(), wall.getValue())) {
                return false;
            }
        }
        return true;
    }

    private boolean isRight(PlacedMachine machine, Structure structure, int direction, Block block, char letter) {
        if (isController.test(block)) {
            return false;
        }
        if (!block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
            return machine.direction() == direction;   // nobody can have changed it
        }
        return structure.matches(letter, block);
    }

    private static Map<Block, Character> blocks(PlacedMachine machine, Structure structure, int direction) {
        Map<Block, Character> blocks = new LinkedHashMap<>();
        structure.pattern().directions().get(direction).forEach((pos, letter) -> blocks.put(at(machine, pos), letter));
        return blocks;
    }

    private static Block at(PlacedMachine machine, Pos pos) {
        return machine.block().getRelative(pos.x(), pos.y(), pos.z());
    }

    /** What to build, in the direction that needs the least work. */
    Map<Block, Character> missing(PlacedMachine machine) {
        Structure structure = machine.blueprint().structure();
        Map<Block, Character> best = Map.of();
        for (int direction = 0; direction < 4; direction++) {
            Map<Block, Character> missing = blocks(machine, structure, direction);
            int turned = direction;
            missing.entrySet().removeIf(wall -> isRight(machine, structure, turned, wall.getKey(), wall.getValue()));
            if (direction == 0 || missing.size() < best.size()) {
                best = missing;
            }
        }
        return best;
    }

    /** A block has changed: its machine looks again at the next tick, and so do those that wait for a block near it. */
    public void changed(Block block) {
        owners.getOrDefault(block, List.of()).forEach(PlacedMachine::wakeBuilt);
        covers.forEach((machine, shown) -> {
            if (shown.light().equals(block)) {
                machine.wake();
            }
        });
        for (PlacedMachine machine : List.copyOf(incomplete)) {
            int radius = machine.blueprint().structure().pattern().radius();
            Block from = machine.block();
            if (from.getWorld().equals(block.getWorld()) && Math.abs(from.getX() - block.getX()) <= radius
                    && Math.abs(from.getY() - block.getY()) <= radius
                    && Math.abs(from.getZ() - block.getZ()) <= radius) {
                machine.wakeBuilt();
            }
        }
    }

    /** The walls of a chunk can be seen again. */
    void loaded(Chunk chunk) {
        for (PlacedMachine machine : List.copyOf(incomplete)) {
            wakeIfNear(machine, chunk);
        }
        for (PlacedMachine machine : List.copyOf(walls.keySet())) {
            wakeIfNear(machine, chunk);
        }
    }

    private static void wakeIfNear(PlacedMachine machine, Chunk chunk) {
        Block block = machine.block();
        if (block.getWorld().equals(chunk.getWorld()) && Math.abs((block.getX() >> 4) - chunk.getX()) <= 1
                && Math.abs((block.getZ() >> 4) - chunk.getZ()) <= 1) {   // the radius is 16 at most
            machine.wake();
        }
    }

    private void free(PlacedMachine machine) {
        uncover(machine);
        for (Block wall : walls.getOrDefault(machine, Set.of())) {
            owners.computeIfPresent(wall, (block, machines) -> {
                machines.remove(machine);
                return machines.isEmpty() ? null : machines;
            });
        }
        walls.remove(machine);
    }

    void remove(PlacedMachine machine) {
        incomplete.remove(machine);
        free(machine);
    }
}
