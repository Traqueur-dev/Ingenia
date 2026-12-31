package fr.traqueur.ingenia.internal.store;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.Arrays;
import java.util.Map;

/** A machine in a container. Reading one that a more recent version wrote is refused. */
final class MachineDataType implements PersistentDataType<PersistentDataContainer, MachineData> {

    private static final int FORMAT = 1;

    private final ItemsDataType items;
    private final NamespacedKey format;
    private final NamespacedKey type;
    private final NamespacedKey direction;
    private final NamespacedKey fuel;
    private final NamespacedKey progress;
    private final NamespacedKey sources;
    private final NamespacedKey slots;
    private final NamespacedKey pending;

    MachineDataType(String namespace) {
        this.items = new ItemsDataType(namespace);
        this.format = new NamespacedKey(namespace, "format");
        this.type = new NamespacedKey(namespace, "type");
        this.direction = new NamespacedKey(namespace, "direction");
        this.fuel = new NamespacedKey(namespace, "fuel");
        this.progress = new NamespacedKey(namespace, "progress");
        this.sources = new NamespacedKey(namespace, "sources");
        this.slots = new NamespacedKey(namespace, "slots");
        this.pending = new NamespacedKey(namespace, "pending");
    }

    @Override
    public Class<PersistentDataContainer> getPrimitiveType() {
        return PersistentDataContainer.class;
    }

    @Override
    public Class<MachineData> getComplexType() {
        return MachineData.class;
    }

    @Override
    public PersistentDataContainer toPrimitive(MachineData machine, PersistentDataAdapterContext context) {
        PersistentDataContainer data = context.newPersistentDataContainer();
        data.set(format, INTEGER, FORMAT);
        data.set(type, STRING, machine.type().toString());
        data.set(direction, INTEGER, machine.direction());
        data.set(fuel, INTEGER, machine.fuel());
        data.set(progress, INTEGER_ARRAY, machine.progress().stream().mapToInt(Integer::intValue).toArray());
        data.set(sources, items, machine.sources());
        data.set(slots, items, machine.slots());
        data.set(pending, items, machine.pending());
        return data;
    }

    @Override
    public MachineData fromPrimitive(PersistentDataContainer data, PersistentDataAdapterContext context) {
        NamespacedKey name = NamespacedKey.fromString(data.getOrDefault(type, STRING, ""));
        if (data.getOrDefault(format, INTEGER, 0) != FORMAT || name == null) {
            throw new IllegalArgumentException("Not a machine of this version");
        }
        return new MachineData(name, data.getOrDefault(direction, INTEGER, -1), data.getOrDefault(fuel, INTEGER, 0),
                Arrays.stream(data.getOrDefault(progress, INTEGER_ARRAY, new int[0])).boxed().toList(),
                data.getOrDefault(sources, items, Map.of()), data.getOrDefault(slots, items, Map.of()),
                data.getOrDefault(pending, items, Map.of()));
    }
}
