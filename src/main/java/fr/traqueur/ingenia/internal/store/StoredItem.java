package fr.traqueur.ingenia.internal.store;

import org.bukkit.inventory.ItemStack;

/** One item in bytes, and how many there are. A stack that only grows or shrinks is not converted again. */
public record StoredItem(byte[] item, int amount) {

    public ItemStack read() {
        return ItemStack.deserializeBytes(item).asQuantity(amount);
    }
}
