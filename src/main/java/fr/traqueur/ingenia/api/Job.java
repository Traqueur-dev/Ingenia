package fr.traqueur.ingenia.api;

import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Function;

/**
 * The work to do on one input.
 *
 * @param consumed the number of items taken from the input at the end
 * @param ticks    the duration
 * @param results  called once, at the end. When it fails, nothing is consumed
 */
public record Job(int consumed, int ticks, Function<Machine, List<ItemStack>> results) {

    /** Refuses a work without a duration or without a cost: the machine would never sleep. */
    public Job {
        if (consumed < 1 || ticks < 1) {
            throw new IllegalArgumentException("consumed and ticks must be at least 1");
        }
    }
}
