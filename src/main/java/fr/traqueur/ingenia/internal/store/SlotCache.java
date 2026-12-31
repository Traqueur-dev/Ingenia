package fr.traqueur.ingenia.internal.store;

import org.bukkit.inventory.ItemStack;

import java.util.HashMap;
import java.util.Map;

/** Converting an item is expensive: only the slots whose item changed are converted. */
public final class SlotCache {

    private record Known(ItemStack item, StoredItem stored) {}

    private final Map<String, Known> slots = new HashMap<>();

    /** When a machine is loaded, the bytes are already known. */
    public void put(String slot, ItemStack item, StoredItem stored) {
        slots.put(slot, new Known(item.clone(), stored));
    }

    public Map<String, StoredItem> update(Map<String, ItemStack> items) {
        slots.keySet().retainAll(items.keySet());
        Map<String, StoredItem> result = new HashMap<>();
        items.forEach((slot, item) -> {
            Known known = slots.get(slot);
            if (known == null || !known.item().isSimilar(item)) {
                put(slot, item, new StoredItem(item.asOne().serializeAsBytes(), item.getAmount()));
            } else if (known.stored().amount() != item.getAmount()) {
                put(slot, item, new StoredItem(known.stored().item(), item.getAmount()));
            }
            result.put(slot, slots.get(slot).stored());
        });
        return result;
    }
}
