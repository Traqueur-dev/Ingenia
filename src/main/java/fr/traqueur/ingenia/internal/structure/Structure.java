package fr.traqueur.ingenia.internal.structure;

import com.destroystokyo.paper.ParticleBuilder;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

/**
 * The blocks that a machine needs around it.
 *
 * @param effect shows that it has just been completed
 * @param cover  the model shown over it while it is complete, or null
 */
public record Structure(Pattern pattern, Map<Character, List<Part>> parts, boolean effect,
                        @Nullable Cover cover) {

    private static final int PARTICLES = 200;
    private static final int RANGE = 32;

    /** A block that fits, and the item that shows it to a player. */
    public record Part(Predicate<Block> block, ItemStack item) {}

    public boolean matches(char letter, Block block) {
        return parts.get(letter).stream().anyMatch(part -> part.block().test(block));
    }

    public ItemStack example(char letter) {
        return parts.get(letter).getFirst().item();
    }

    /** Draws its outline and plays a sound, for the players around: it is built right. */
    public void celebrate(Block controller, int direction) {
        if (!effect) {
            return;
        }
        Location origin = controller.getLocation();
        List<Player> players = List.copyOf(origin.getNearbyPlayers(RANGE));
        ParticleBuilder particle = Particle.HAPPY_VILLAGER.builder().count(1).extra(0).receivers(players);
        pattern.box(direction).outline(PARTICLES).forEach(point -> particle.location(origin.clone().add(point)).spawn());
        origin.getWorld().playSound(origin.toCenterLocation(), Sound.BLOCK_BEACON_ACTIVATE, SoundCategory.BLOCKS, 1, 1.5F);
    }
}
