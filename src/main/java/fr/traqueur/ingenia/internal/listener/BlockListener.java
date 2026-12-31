package fr.traqueur.ingenia.internal.listener;

import com.destroystokyo.paper.event.block.BlockDestroyEvent;
import fr.traqueur.ingenia.internal.machine.Machines;
import fr.traqueur.ingenia.internal.machine.PlacedMachine;
import org.bukkit.ExplosionResult;
import org.bukkit.GameMode;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFadeEvent;
import org.bukkit.event.block.BlockFormEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;

/** The life of the block. A machine is as safe as a chest, and never disappears without its content. */
public final class BlockListener implements Listener {

    private final Machines machines;

    public BlockListener(Machines machines) {
        this.machines = machines;
    }

    // ---- Placed, opened, broken

    /** An item of a type that is gone would only give an ordinary block. */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void refuseUnknown(BlockPlaceEvent event) {
        NamespacedKey type = machines.typeOf(event.getItemInHand());
        if (type != null && !machines.isRegistered(type)) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onPlace(BlockPlaceEvent event) {
        if (!event.canBuild()) {
            return;
        }
        Block block = event.getBlockPlaced();
        if (machines.isAt(block)) {
            machines.release(block, false);   // WorldEdit had removed the block, not the content
        }
        machines.place(block, machines.typeOf(event.getItemInHand()));
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onInteract(PlayerInteractEvent event) {
        Block block = event.getClickedBlock();
        PlacedMachine machine = block == null ? null : machines.owner(block);
        Player player = event.getPlayer();
        if (machine == null || event.getAction() != Action.RIGHT_CLICK_BLOCK
                || event.useInteractedBlock() == Event.Result.DENY
                || player.getGameMode() == GameMode.SPECTATOR) {
            return;
        }
        PlayerInventory items = player.getInventory();
        if (player.isSneaking() && !(items.getItemInMainHand().isEmpty() && items.getItemInOffHand().isEmpty())) {
            return;   // like on a chest: to place a block against it
        }
        event.setCancelled(true);
        if (event.getHand() == EquipmentSlot.HAND) {
            machines.open(player, machine);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void replaceDrops(BlockBreakEvent event) {
        if (machines.at(event.getBlock()) != null) {
            event.setDropItems(false);
            event.setExpToDrop(0);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onBreak(BlockBreakEvent event) {
        if (machines.isAt(event.getBlock())) {
            machines.release(event.getBlock(), event.getPlayer().getGameMode() != GameMode.CREATIVE);
        }
    }

    // ---- Destroyed

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(EntityExplodeEvent event) {
        explode(event.blockList(), event.getExplosionResult());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onExplosion(BlockExplodeEvent event) {
        explode(event.blockList(), event.getExplosionResult());
    }

    private void explode(List<Block> blocks, ExplosionResult result) {
        if (result == ExplosionResult.KEEP || result == ExplosionResult.TRIGGER_BLOCK) {
            return;   // a wind charge breaks nothing
        }
        blocks.removeIf(block -> {
            boolean working = machines.at(block) != null;
            if (machines.isAt(block)) {
                machines.release(block, true);
            }
            if (working) {
                block.setType(Material.AIR);   // otherwise the server drops an ordinary block too
            }
            return working;
        });
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onDestroy(BlockDestroyEvent event) {
        if (machines.isAt(event.getBlock())) {
            event.setWillDrop(machines.at(event.getBlock()) == null);
            machines.release(event.getBlock(), true);
        }
    }

    // ---- Moved or transformed: refused

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonExtendEvent event) {
        event.setCancelled(event.getBlocks().stream().anyMatch(this::isHeld));
    }

    @EventHandler(ignoreCancelled = true)
    public void onPiston(BlockPistonRetractEvent event) {
        event.setCancelled(event.getBlocks().stream().anyMatch(this::isHeld));
    }

    /** A wall of a complete structure is held too. */
    private boolean isHeld(Block block) {
        return machines.isAt(block) || machines.owner(block) != null;
    }

    /** An enderman, a wither, an axe on a log... */
    @EventHandler(ignoreCancelled = true)
    public void onChange(EntityChangeBlockEvent event) {
        protect(event.getBlock(), event);
    }

    @EventHandler(ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        protect(event.getBlock(), event);
    }

    /** Ice that melts, grass that dies... */
    @EventHandler(ignoreCancelled = true)
    public void onFade(BlockFadeEvent event) {
        protect(event.getBlock(), event);
    }

    /** Copper that oxidizes. */
    @EventHandler(ignoreCancelled = true)
    public void onForm(BlockFormEvent event) {
        protect(event.getBlock(), event);
    }

    private void protect(Block block, Cancellable event) {
        if (machines.isAt(block)) {
            event.setCancelled(true);
        }
    }
}
