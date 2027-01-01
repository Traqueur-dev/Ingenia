package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.api.MachineType;
import fr.traqueur.ingenia.api.Processor;
import fr.traqueur.ingenia.internal.menu.Arrow;
import fr.traqueur.ingenia.internal.menu.Layout;
import fr.traqueur.ingenia.internal.menu.Placeholders;
import fr.traqueur.ingenia.internal.structure.Structure;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.Tag;
import org.bukkit.block.Block;
import org.bukkit.block.TileState;
import org.bukkit.block.data.Bisected;
import org.bukkit.block.data.type.Bed;
import org.bukkit.inventory.ItemStack;
import org.bukkit.persistence.PersistentDataType;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Everything the builder was given, checked once. */
public record Blueprint(NamespacedKey key, ItemStack item, @Nullable CustomBlock custom,
                        @Nullable Structure structure, String title, Layout layout, Map<Character, Material> decor,
                        Map<Character, NamedSlot> slots, Map<Material, Integer> fuels, Processor processor,
                        List<String> progressBar, Arrow arrow, int refresh) implements MachineType {

    /** Without an item, the processor chooses what goes in. */
    public record NamedSlot(String name, @Nullable Material item) {}

    /**
     * @param custom    the block, when it is not the one of the item
     * @param structure the walls, or null for a machine of one block
     */
    public static Blueprint create(NamespacedKey key, ItemStack item, @Nullable CustomBlock custom,
                                   @Nullable Structure structure, String title, List<String> rows, Map<Character, Material> decor, Map<Character, NamedSlot> slots,
                                   Map<Material, Integer> fuels, Processor processor, List<String> progressBar,
                                   Arrow arrow, int refresh) {
        if (custom == null) {
            checkBlock(item.getType());
        }
        Map<Character, String> names = new HashMap<>();
        slots.forEach((letter, slot) -> names.put(letter, slot.name()));
        Layout layout = Layout.parse(rows, decor.keySet(), names);
        Placeholders.check(title, layout.works(), progressBar);

        decor.values().forEach(material -> check(material.isItem() && !material.isAir(), "decor: " + material + " is not an item"));
        check(arrow.items().stream().noneMatch(ItemStack::isEmpty), "arrow: air cannot be shown");
        check(refresh >= 1, "refresh: at least 1 tick is needed");
        check(fuels.values().stream().allMatch(ticks -> ticks >= 1), "fuel: at least 1 tick is needed");
        boolean slot = !layout.positions(Layout.Kind.FUEL).isEmpty();
        check(slot || fuels.isEmpty(), "layout: an F slot is needed for the fuel");
        check(!slot || !fuels.isEmpty(), "layout: there is an F slot, but no fuel");

        ItemStack marked = item.asOne();
        marked.editPersistentDataContainer(data -> data.set(marker(key), PersistentDataType.STRING, key.toString()));
        return new Blueprint(key, marked, custom, structure, title, layout, Map.copyOf(decor), Map.copyOf(slots), Map.copyOf(fuels),
                processor, progressBar, arrow, refresh);
    }

    private static void check(boolean valid, String problem) {
        if (!valid) {
            throw new IllegalArgumentException(problem);
        }
    }

    /** The block must stay in place, and leave its clicks and its content to Ingenia. */
    private static void checkBlock(Material block) {
        String problem = null;
        if (!block.isBlock() || block.isAir()) {
            problem = "is not a block";
        } else if (block.createBlockData().createBlockState() instanceof TileState) {
            problem = "already has its own content";
        } else if (block.hasGravity()) {
            problem = "falls";
        } else if (!block.isSolid() || !block.isCollidable()) {
            problem = "can break on its own";
        } else if (Tag.LEAVES.isTagged(block)) {
            problem = "disappears on its own";
        } else if (block.createBlockData() instanceof Bed || block.createBlockData() instanceof Bisected
                && !Tag.STAIRS.isTagged(block) && !Tag.TRAPDOORS.isTagged(block)) {
            problem = "takes two blocks";
        }
        check(problem == null, "item: " + block.getKey().getKey() + " cannot be a machine, it " + problem);
    }

    /** The key of the type in the data of an item. */
    private static NamespacedKey marker(NamespacedKey type) {
        return new NamespacedKey(type.getNamespace(), "machine");
    }

    /** The type of an item given by {@link MachineType#item()}, even if it is not registered any more. */
    static @Nullable NamespacedKey typeOf(ItemStack item, String namespace) {
        String key = item.getPersistentDataContainer().get(new NamespacedKey(namespace, "machine"), PersistentDataType.STRING);
        return key == null ? null : NamespacedKey.fromString(key);
    }

    @Override
    public ItemStack item() {
        return item.clone();
    }

    /** Is it still the block of this machine? */
    public boolean isOn(Block block) {
        return custom == null ? block.getType() == item.getType() : custom.matches(block);
    }

    /** The names of the slots that the processor fills. */
    public List<String> freeSlots() {
        return slots.values().stream().filter(slot -> slot.item() == null).map(NamedSlot::name).toList();
    }

    /** Can this item be put in this slot of the menu? */
    public boolean accepts(int position, ItemStack item) {
        Layout.Slot slot = layout.slots().get(position);
        return switch (slot.kind()) {
            case INPUT -> processor.accepts(item);
            case FUEL -> fuels.containsKey(item.getType());
            case NAMED -> {
                Material only = slots.get(slot.letter()).item();
                yield only == null ? processor.accepts(slot.name(), item) : only == item.getType();
            }
            default -> false;
        };
    }
}
