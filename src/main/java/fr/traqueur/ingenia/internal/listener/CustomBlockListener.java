package fr.traqueur.ingenia.internal.listener;

import fr.traqueur.ingenia.internal.machine.CustomBlock;
import fr.traqueur.ingenia.internal.machine.Machines;
import fr.traqueur.ingenia.internal.machine.PlacedMachine;
import org.bukkit.ExplosionResult;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;

import java.util.List;

/**
 * The machines on the block of another plugin. Such a plugin removes its block, drops its own item and refuses the clicks
 * at the priority HIGH or HIGHEST: everything is done just before, and it finds nothing left to do.
 */
public final class CustomBlockListener implements Listener {

    private final Machines machines;
    private final BlockListener blocks;

    public CustomBlockListener(Machines machines, BlockListener blocks) {
        this.machines = machines;
        this.blocks = blocks;
    }

    /** Nexo places its own block in hand at the priority HIGH: once the click is cancelled, it does not. */
    @EventHandler(priority = EventPriority.NORMAL)
    public void onInteract(PlayerInteractEvent event) {
        PlacedMachine machine = event.getClickedBlock() == null ? null : machines.owner(event.getClickedBlock());
        if (machine != null && (machine.blueprint().custom() != null || machine.blueprint().structure() != null)) {
            blocks.onInteract(event);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        remove(event.getBlock(), event.getPlayer().getGameMode() != GameMode.CREATIVE);
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        explode(event.blockList(), event.getExplosionResult());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onExplosion(BlockExplodeEvent event) {
        explode(event.blockList(), event.getExplosionResult());
    }

    private void explode(List<Block> blocks, ExplosionResult result) {
        if (result != ExplosionResult.KEEP && result != ExplosionResult.TRIGGER_BLOCK) {
            blocks.removeIf(block -> remove(block, true));
        }
    }

    private boolean remove(Block block, boolean withItem) {
        CustomBlock custom = customBlock(block);
        if (custom == null) {
            return false;
        }
        custom.hook().remove(block);
        machines.release(block, withItem);
        return true;
    }

    private CustomBlock customBlock(Block block) {
        PlacedMachine machine = machines.at(block);
        return machine == null ? null : machine.blueprint().custom();
    }
}
