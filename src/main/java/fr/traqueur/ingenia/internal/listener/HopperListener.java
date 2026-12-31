package fr.traqueur.ingenia.internal.listener;

import fr.traqueur.ingenia.internal.machine.Machines;
import fr.traqueur.ingenia.internal.machine.PlacedMachine;
import org.bukkit.block.BlockState;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.HopperInventorySearchEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** The hoppers of the game keep their pace and their redstone. Only the choice of the slots is made here. */
public final class HopperListener implements Listener {

    private record Move(PlacedMachine machine, Inventory hopper, boolean in, int amount) {}

    private final Machines machines;
    private final List<Move> moves = new ArrayList<>();

    public HopperListener(Machines machines) {
        this.machines = machines;
    }

    /** A hopper looks for a container: a machine is one. */
    @EventHandler
    public void onSearch(HopperInventorySearchEvent event) {
        PlacedMachine machine = machines.owner(event.getSearchBlock());
        if (machine != null && machines.acceptsHoppers(event.getSearchBlock().getWorld())) {
            event.setInventory(machine.getInventory());
        }
    }

    /** The game would use any slot, decoration included. The hopper cannot be changed during the event: it waits. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onMove(InventoryMoveItemEvent event) {
        if (event.getDestination().getHolder(false) instanceof PlacedMachine machine) {
            event.setCancelled(true);
            moves.add(new Move(machine, event.getSource(), true, event.getItem().getAmount()));
        } else if (event.getSource().getHolder(false) instanceof PlacedMachine machine) {
            event.setCancelled(true);
            moves.add(new Move(machine, event.getDestination(), false, event.getItem().getAmount()));
        }
    }

    /** At the next tick. */
    public void tick() {
        List<Move> now = List.copyOf(moves);
        moves.clear();
        for (Move move : now) {
            // The chunk of the hopper can have been unloaded since, and saved with its items
            if (!move.machine().isRemoved() && move.hopper().getLocation() != null
                    && move.hopper().getLocation().isChunkLoaded()) {
                machines.attempt(move.machine(), () -> apply(move));
            }
        }
    }

    private void apply(Move move) {
        boolean moved = false;
        for (int count = 0; count < move.amount(); count++) {
            if (!(move.in() ? push(move) : pull(move))) {
                break;
            }
            moved = true;
        }
        if (moved && move.hopper().getHolder(false) instanceof BlockState hopper) {
            hopper.update();   // otherwise its chunk does not know that it must be saved
        }
    }

    /** Any item of the hopper that fits: one that does not never blocks the others. */
    private boolean push(Move move) {
        for (ItemStack item : move.hopper().getContents()) {
            if (item != null && move.machine().insertOne(item)) {
                item.subtract(1);
                return true;
            }
        }
        return false;
    }

    private boolean pull(Move move) {
        for (ItemStack output : move.machine().outputs()) {
            if (move.hopper().addItem(output.asOne()).isEmpty()) {
                output.subtract(1);
                move.machine().wake();
                return true;
            }
        }
        return false;
    }
}
