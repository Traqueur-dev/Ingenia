package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.internal.structure.Pos;
import fr.traqueur.ingenia.internal.structure.Structure;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Which machine holds which wall. A wall belongs to one machine: the first one that is complete keeps it. */
public final class Structures {

    /** Not complete yet, or no longer. */
    public static final int NONE = -1;

    private final Map<Block, PlacedMachine> owners = new HashMap<>();
    private final Map<PlacedMachine, Set<Block>> walls = new HashMap<>();
    private final Set<PlacedMachine> incomplete = new HashSet<>();
    private final Predicate<Block> isController;

    /** @param isController true for the block of any machine, working or not: it cannot be a wall */
    public Structures(Predicate<Block> isController) {
        this.isController = isController;
    }

    /** The machine whose complete structure holds this wall. */
    public @Nullable PlacedMachine owner(Block wall) {
        return owners.get(wall);
    }

    /** Looks at the world again. True when the machine can work. */
    boolean check(PlacedMachine machine) {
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
                blocks.forEach(block -> owners.put(block, machine));
            }
            incomplete.remove(machine);
        }
        machine.setDirection(direction);
        return direction != NONE;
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
        PlacedMachine owner = owners.get(block);
        if (owner != null && owner != machine || isController.test(block)) {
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

    /** What to build, in the direction that needs the least work. Empty when only the walls of a neighbour fit. */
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
        PlacedMachine owner = owners.get(block);
        if (owner != null) {
            owner.wake();
        }
        wakeNear(block, 0);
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

    private void wakeNear(Block block, int distance) {
        for (PlacedMachine machine : List.copyOf(incomplete)) {
            int radius = machine.blueprint().structure().pattern().radius() + distance;
            Location from = machine.location();
            if (from.getWorld().equals(block.getWorld()) && Math.abs(from.getBlockX() - block.getX()) <= radius
                    && Math.abs(from.getBlockY() - block.getY()) <= radius
                    && Math.abs(from.getBlockZ() - block.getZ()) <= radius) {
                machine.wake();
            }
        }
    }

    /** Its walls can be used by a neighbour. */
    private void free(PlacedMachine machine) {
        Set<Block> freed = walls.remove(machine);
        if (freed != null) {
            freed.forEach(owners::remove);
            wakeNear(machine.block(), machine.blueprint().structure().pattern().radius());
        }
    }

    void remove(PlacedMachine machine) {
        incomplete.remove(machine);
        free(machine);
    }
}
