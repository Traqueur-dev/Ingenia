package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.api.Hook;
import org.bukkit.block.Block;

/** The block of another plugin. */
public record CustomBlock(Hook hook, String id) {

    public boolean matches(Block block) {
        return hook.matches(id, block);
    }

    boolean isSame(CustomBlock other) {
        return hook == other.hook && id.equals(other.id);
    }
}
