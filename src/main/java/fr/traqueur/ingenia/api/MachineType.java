package fr.traqueur.ingenia.api;

import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;

/** The model of a machine, made by {@link Ingenia#machine}. */
public interface MachineType {

    /**
     * Returns its id, saved with the machines.
     *
     * @return the name given to {@link Ingenia#machine}, in the namespace of your plugin
     */
    NamespacedKey key();

    /**
     * Returns the item to give to the players. Placing it creates a machine, an ordinary block does not.
     *
     * @return a new item
     */
    ItemStack item();
}
