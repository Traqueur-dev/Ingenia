package fr.traqueur.ingenia.api;

import org.bukkit.Location;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/** A machine placed in a world. */
public interface Machine {

    /**
     * Returns its model.
     *
     * @return the type made by {@link Ingenia#machine}
     */
    MachineType type();

    /**
     * Returns where it is.
     *
     * @return the location of its block
     */
    Location location();

    /**
     * Returns what it is doing.
     *
     * @return the current state
     */
    MachineState state();

    /**
     * Returns the progress of an input.
     *
     * @param input the input, from 0
     * @return from 0 to 1, 0 when the input is not being processed
     */
    double progress(int input);

    /**
     * Returns the item in an input.
     *
     * @param input the input, from 0
     * @return a copy, or null when it is empty
     */
    @Nullable ItemStack input(int input);

    /**
     * Returns the item in a named slot.
     *
     * @param slot the name given to the slot
     * @return a copy, or null when it is empty
     * @throws IllegalArgumentException when no slot has this name
     */
    @Nullable ItemStack item(String slot);

    /**
     * Takes items from a named slot. Only inside {@link Job#results()}: they are
     * really taken once the results are known.
     *
     * @param slot   the name given to the slot
     * @param amount the number of items
     * @return false, without taking anything, when there are not enough of them
     */
    boolean take(String slot, int amount);

    /**
     * Takes items from the outputs, like a hopper. Possible at any time, and never undone.
     *
     * @param amount the most items to take, at least 1
     * @return items of a single kind, or an empty item when there is nothing to take
     */
    ItemStack takeOutput(int amount);
}
