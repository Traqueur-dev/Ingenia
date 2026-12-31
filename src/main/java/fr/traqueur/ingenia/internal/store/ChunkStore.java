package fr.traqueur.ingenia.internal.store;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** Reads and writes the machines in their chunk, in the name of the host plugin. */
public final class ChunkStore {

    private static final String PREFIX = "machine_";

    private final String namespace;
    private final MachineDataType type;

    public ChunkStore(Plugin plugin) {
        this.namespace = new NamespacedKey(plugin, "machine").getNamespace();
        this.type = new MachineDataType(namespace);
    }

    /** One key per machine: its neighbours are never written again. */
    public void save(Chunk chunk, Block block, MachineData machine) {
        chunk.getPersistentDataContainer().set(key(block), type, machine);
    }

    /** Empty when the data was written by a more recent version. */
    public Optional<MachineData> load(Chunk chunk, Block block) {
        try {
            return Optional.ofNullable(chunk.getPersistentDataContainer().get(key(block), type));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public void delete(Block block) {
        block.getChunk().getPersistentDataContainer().remove(key(block));
    }

    /** The blocks of a chunk that have data, readable or not. */
    public List<Block> blocks(Chunk chunk) {
        PersistentDataContainer container = chunk.getPersistentDataContainer();
        if (container.isEmpty()) {
            return List.of();
        }
        List<Block> blocks = new ArrayList<>();
        for (NamespacedKey name : container.getKeys()) {
            if (name.getNamespace().equals(namespace) && name.getKey().startsWith(PREFIX)) {
                String[] at = name.getKey().substring(PREFIX.length()).split("_");
                blocks.add(chunk.getWorld().getBlockAt(
                        Integer.parseInt(at[0]), Integer.parseInt(at[1]), Integer.parseInt(at[2])));
            }
        }
        return blocks;
    }

    private NamespacedKey key(Block block) {
        return new NamespacedKey(namespace, PREFIX + block.getX() + "_" + block.getY() + "_" + block.getZ());
    }
}
