package fr.traqueur.ingenia.api;

import org.bukkit.inventory.ItemStack;

import java.util.Optional;

/** Your code: what goes in, and the work it gives. */
public interface Processor {

    /**
     * Can this item go in an input? Called often, it has to be fast.
     *
     * @param item the item, not to be modified
     * @return true to let it in
     */
    boolean accepts(ItemStack item);

    /**
     * Can this item go in a slot made with {@link MachineBuilder#slot(char, String)}? Called often, it has to be fast.
     *
     * @param slot the name of the slot
     * @param item the item, not to be modified
     * @return true to let it in, false by default
     */
    default boolean accepts(String slot, ItemStack item) {
        return false;
    }

    /**
     * An input is free: what is there to do? Called again after a restart, with the same item, and when an item moves.
     * A machine without input is asked too, with an empty item: its work consumes 0.
     *
     * @param input   a copy of the item in the input
     * @param machine the machine
     * @return the work, or empty to leave the item where it is
     */
    Optional<Job> next(ItemStack input, Machine machine);
}
