package fr.traqueur.ingenia.api;

import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.Function;

/**
 * The work to do on one input.
 *
 * @param consumed the number of items taken from the input at the end. With 0 the input stays, and the work starts again
 *                 until the outputs are full
 * @param ticks    the duration
 * @param results  called once, at the end. When it fails, nothing is consumed
 */
public record Job(int consumed, int ticks, Function<Machine, List<ItemStack>> results) {

    /** Refuses a work without a duration: the machine would never stop. */
    public Job {
        if (consumed < 0 || ticks < 1) {
            throw new IllegalArgumentException("consumed must be at least 0, and ticks at least 1");
        }
    }
}
