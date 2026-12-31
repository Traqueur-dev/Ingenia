package fr.traqueur.ingenia.internal.store;

import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.Plugin;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/** Reads and writes the machines in their chunk, in the name of the host plugin. */
public final class ChunkStore {

    private static final int FORMAT = 1;
    private static final String PREFIX = "machine_";

    private final Plugin plugin;
    private final String namespace;

    public ChunkStore(Plugin plugin) {
        this.plugin = plugin;
        this.namespace = key("machine").getNamespace();
    }

    public void save(Chunk chunk, Block block, MachineData machine) {
        PersistentDataContainer container = chunk.getPersistentDataContainer();
        PersistentDataContainer data = container.getAdapterContext().newPersistentDataContainer();
        data.set(key("format"), PersistentDataType.INTEGER, FORMAT);
        data.set(key("type"), PersistentDataType.STRING, machine.type().toString());
        data.set(key("direction"), PersistentDataType.INTEGER, machine.direction());
        data.set(key("fuel"), PersistentDataType.INTEGER, machine.fuel());
        data.set(key("progress"), PersistentDataType.INTEGER_ARRAY,
                machine.progress().stream().mapToInt(Integer::intValue).toArray());
        data.set(key("sources"), PersistentDataType.TAG_CONTAINER, write(container, machine.sources()));
        data.set(key("slots"), PersistentDataType.TAG_CONTAINER, write(container, machine.slots()));
        data.set(key("pending"), PersistentDataType.TAG_CONTAINER, write(container, machine.pending()));
        // One key per machine: its neighbours are never written again
        container.set(key(block), PersistentDataType.TAG_CONTAINER, data);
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

    /** Empty when the data was written by a more recent version. */
    public Optional<MachineData> load(Chunk chunk, Block block) {
        PersistentDataContainer data = chunk.getPersistentDataContainer().get(key(block), PersistentDataType.TAG_CONTAINER);
        if (data == null || data.getOrDefault(key("format"), PersistentDataType.INTEGER, 0) != FORMAT) {
            return Optional.empty();
        }
        NamespacedKey type = NamespacedKey.fromString(data.getOrDefault(key("type"), PersistentDataType.STRING, ""));
        if (type == null) {
            return Optional.empty();
        }
        List<Integer> progress = new ArrayList<>();
        for (int ticks : data.getOrDefault(key("progress"), PersistentDataType.INTEGER_ARRAY, new int[0])) {
            progress.add(ticks);
        }
        return Optional.of(new MachineData(type,
                data.getOrDefault(key("direction"), PersistentDataType.INTEGER, -1), data.getOrDefault(key("fuel"), PersistentDataType.INTEGER, 0), progress,
                read(data, "sources"), read(data, "slots"), read(data, "pending")));
    }

    private PersistentDataContainer write(PersistentDataContainer chunk, Map<String, StoredItem> items) {
        PersistentDataContainer data = chunk.getAdapterContext().newPersistentDataContainer();
        items.forEach((slot, stored) -> {
            PersistentDataContainer item = data.getAdapterContext().newPersistentDataContainer();
            item.set(key("item"), PersistentDataType.BYTE_ARRAY, stored.item());
            item.set(key("amount"), PersistentDataType.INTEGER, stored.amount());
            data.set(key(slot), PersistentDataType.TAG_CONTAINER, item);
        });
        return data;
    }

    private Map<String, StoredItem> read(PersistentDataContainer machine, String name) {
        PersistentDataContainer data = machine.get(key(name), PersistentDataType.TAG_CONTAINER);
        Map<String, StoredItem> items = new HashMap<>();
        if (data != null) {
            data.getKeys().forEach(slot -> {
                PersistentDataContainer item = data.get(slot, PersistentDataType.TAG_CONTAINER);
                items.put(slot.getKey(), new StoredItem(item.get(key("item"), PersistentDataType.BYTE_ARRAY),
                        item.get(key("amount"), PersistentDataType.INTEGER)));
            });
        }
        return items;
    }

    private NamespacedKey key(Block block) {
        return key(PREFIX + block.getX() + "_" + block.getY() + "_" + block.getZ());
    }

    private NamespacedKey key(String name) {
        return new NamespacedKey(plugin, name);
    }
}
