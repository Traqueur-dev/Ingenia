package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.api.Machine;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.function.BiFunction;
import java.util.function.Predicate;

/** One item of the input becomes the results. */
public record Recipe(Predicate<ItemStack> input, int ticks, BiFunction<ItemStack, Machine, List<ItemStack>> results) {}
