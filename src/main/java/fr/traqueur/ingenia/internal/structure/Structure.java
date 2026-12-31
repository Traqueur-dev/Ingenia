package fr.traqueur.ingenia.internal.structure;

import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/** The blocks that a machine needs around it. */
public record Structure(Pattern pattern, Map<Character, List<Part>> parts) {

    /** A block that fits, and the item that shows it to a player. */
    public record Part(Predicate<Block> block, ItemStack item) {}

    public boolean matches(char letter, Block block) {
        return parts.get(letter).stream().anyMatch(part -> part.block().test(block));
    }

    public ItemStack example(char letter) {
        return parts.get(letter).getFirst().item();
    }
}
