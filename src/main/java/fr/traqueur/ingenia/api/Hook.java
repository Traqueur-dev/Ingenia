package fr.traqueur.ingenia.api;

import org.bukkit.block.Block;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

/**
 * Gives access to the items and blocks of another plugin, written {@code name:id}. Blocks only, not furniture.
 *
 * @see Ingenia#registerHook(Hook)
 */
public interface Hook {

    /**
     * The text before the first colon, usually the name of the plugin. The case is ignored.
     *
     * @return the name of the hook
     */
    String name();

    /**
     * Creates an item. The one of a block places it.
     *
     * @param id the text after the first colon
     * @return the item, or null when this id does not exist
     */
    @Nullable ItemStack item(String id);

    /**
     * Tells whether an item is the one of this id. Called at each click in a menu: it should be fast.
     *
     * @param id   the text after the first colon
     * @param item the item, never empty
     * @return true when the item has this id
     */
    boolean matches(String id, ItemStack item);

    /**
     * Tells whether a block is the one of this id. Called at each visit of a machine: it should be fast.
     *
     * @param id    the text after the first colon
     * @param block a block of the world
     * @return true when the block has this id
     */
    boolean matches(String id, Block block);

    /**
     * Removes a block of this plugin, without any drop: Ingenia drops the machine and its content.
     *
     * @param block a block for which {@link #matches} is true
     */
    void remove(Block block);
}
