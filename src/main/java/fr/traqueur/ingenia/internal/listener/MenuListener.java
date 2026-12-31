package fr.traqueur.ingenia.internal.listener;

import fr.traqueur.ingenia.internal.machine.PlacedMachine;
import org.bukkit.entity.HumanEntity;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;

/** The rules of the menu. Everything is refused unless it is known to be right. */
public final class MenuListener implements Listener {

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onClick(InventoryClickEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof PlacedMachine machine) || event.getClickedInventory() == null) {
            return;
        }
        if (!top.equals(event.getClickedInventory())) {
            clickOwnInventory(event, machine);
            return;
        }
        event.setCancelled(true);   // stays so if the processor fails
        event.setCancelled(!isAllowed(event, machine));
        machine.wake();
    }

    private void clickOwnInventory(InventoryClickEvent event, PlacedMachine machine) {
        if (event.getAction() == InventoryAction.COLLECT_TO_CURSOR) {
            event.setCancelled(true);   // it would also collect the decoration of the menu
        } else if (event.getAction() == InventoryAction.MOVE_TO_OTHER_INVENTORY) {
            event.setCancelled(true);   // vanilla would use any slot
            ItemStack item = event.getCurrentItem();
            if (item != null) {
                event.setCurrentItem(machine.insert(item));
            }
        }
    }

    private boolean isAllowed(InventoryClickEvent event, PlacedMachine machine) {
        int slot = event.getSlot();
        if (!machine.blueprint().layout().slots().get(slot).kind().holdsItems()) {
            return false;
        }
        return switch (event.getAction()) {
            case PICKUP_ALL, PICKUP_HALF, PICKUP_SOME, PICKUP_ONE, DROP_ALL_SLOT, DROP_ONE_SLOT,
                 MOVE_TO_OTHER_INVENTORY, CLONE_STACK -> true;
            case PLACE_ALL, PLACE_SOME, PLACE_ONE, SWAP_WITH_CURSOR ->
                    machine.blueprint().accepts(slot, event.getCursor());
            case HOTBAR_SWAP -> {
                ItemStack item = swapped(event);
                yield item == null || item.isEmpty() || machine.blueprint().accepts(slot, item);
            }
            default -> false;
        };
    }

    private ItemStack swapped(InventoryClickEvent event) {
        HumanEntity player = event.getWhoClicked();
        return event.getClick() == ClickType.SWAP_OFFHAND
                ? player.getInventory().getItemInOffHand()
                : player.getInventory().getItem(event.getHotbarButton());
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onDrag(InventoryDragEvent event) {
        Inventory top = event.getView().getTopInventory();
        if (!(top.getHolder(false) instanceof PlacedMachine machine)) {
            return;
        }
        for (int slot : event.getRawSlots()) {
            if (slot < top.getSize() && !machine.blueprint().accepts(slot, event.getOldCursor())) {
                event.setCancelled(true);
                return;
            }
        }
        machine.wake();
    }
}
