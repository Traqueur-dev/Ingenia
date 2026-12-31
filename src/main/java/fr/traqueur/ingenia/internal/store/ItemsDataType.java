package fr.traqueur.ingenia.internal.store;

import org.bukkit.NamespacedKey;
import org.bukkit.persistence.PersistentDataAdapterContext;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;

import java.util.HashMap;
import java.util.Map;

/** Items by the name of their slot. */
final class ItemsDataType implements PersistentDataType<PersistentDataContainer, Map<String, StoredItem>> {

    private final String namespace;
    private final NamespacedKey item;
    private final NamespacedKey amount;

    ItemsDataType(String namespace) {
        this.namespace = namespace;
        this.item = new NamespacedKey(namespace, "item");
        this.amount = new NamespacedKey(namespace, "amount");
    }

    @Override
    public Class<PersistentDataContainer> getPrimitiveType() {
        return PersistentDataContainer.class;
    }

    @Override
    @SuppressWarnings("unchecked")   // a class has no generics
    public Class<Map<String, StoredItem>> getComplexType() {
        return (Class<Map<String, StoredItem>>) (Class<?>) Map.class;
    }

    @Override
    public PersistentDataContainer toPrimitive(Map<String, StoredItem> items, PersistentDataAdapterContext context) {
        PersistentDataContainer data = context.newPersistentDataContainer();
        items.forEach((slot, stored) -> {
            PersistentDataContainer one = context.newPersistentDataContainer();
            one.set(item, BYTE_ARRAY, stored.item());
            one.set(amount, INTEGER, stored.amount());
            data.set(new NamespacedKey(namespace, slot), TAG_CONTAINER, one);
        });
        return data;
    }

    @Override
    public Map<String, StoredItem> fromPrimitive(PersistentDataContainer data, PersistentDataAdapterContext context) {
        Map<String, StoredItem> items = new HashMap<>();
        for (NamespacedKey slot : data.getKeys()) {
            PersistentDataContainer one = data.get(slot, TAG_CONTAINER);
            items.put(slot.getKey(), new StoredItem(one.get(item, BYTE_ARRAY), one.get(amount, INTEGER)));
        }
        return items;
    }
}
