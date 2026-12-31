package fr.traqueur.ingenia.internal.menu;

import fr.traqueur.ingenia.internal.machine.Blueprint;
import fr.traqueur.ingenia.internal.machine.PlacedMachine;
import fr.traqueur.ingenia.internal.nms.NmsAdapter;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** The open menus. They are updated without waking the machines. */
public final class Menus {

    /** What the viewers of a machine see now, to send only what changes. */
    private static final class View {
        private String title;
        private int percent = -1;
    }

    private final Map<PlacedMachine, View> open = new HashMap<>();
    private final Logger logger;
    private @Nullable NmsAdapter nms;   // null: the titles stay still

    public Menus(Logger logger) {
        this.logger = logger;
        this.nms = NmsAdapter.load().orElse(null);
        if (nms == null) {
            logger.warning("Titles cannot move on Minecraft " + Bukkit.getMinecraftVersion() + ", everything else works");
        }
    }

    public void open(HumanEntity player, PlacedMachine machine) {
        View view = open.computeIfAbsent(machine, opened -> new View());
        update(machine, view);
        if (player.openInventory(machine.getInventory()) != null && view.title != null) {
            updateTitle(player, machine, MiniMessage.miniMessage().deserialize(view.title));
        }
    }

    /** Before a machine disappears: nobody keeps a window on an inventory already emptied. */
    public void close(PlacedMachine machine) {
        List.copyOf(machine.getInventory().getViewers()).forEach(HumanEntity::closeInventory);
        open.remove(machine);
    }

    public void tick(long now) {
        open.keySet().removeIf(machine -> machine.getInventory().getViewers().isEmpty());
        open.forEach((machine, view) -> {
            if (now % machine.blueprint().refresh() == 0) {
                update(machine, view);
            }
        });
    }

    private void update(PlacedMachine machine, View view) {
        Blueprint blueprint = machine.blueprint();
        Inventory inventory = machine.getInventory();
        Placeholders.Values values = machine.values();
        int percent = (int) (values.progress()[values.furthest()] * 100);
        if (percent != view.percent) {
            view.percent = percent;
            ItemStack arrow = arrow(percent);
            blueprint.layout().positions(Layout.Kind.ARROW).forEach(slot -> inventory.setItem(slot, arrow));
        }
        if (Placeholders.areIn(blueprint.title())) {
            String title = Placeholders.fill(blueprint.title(), blueprint.progressBar(), values);
            if (!title.equals(view.title)) {
                view.title = title;
                Component text = MiniMessage.miniMessage().deserialize(title);
                List.copyOf(inventory.getViewers()).forEach(viewer -> updateTitle(viewer, machine, text));
            }
        }
    }

    private void updateTitle(HumanEntity viewer, PlacedMachine machine, Component title) {
        // The player may have already closed this menu
        if (nms == null || !machine.getInventory().equals(viewer.getOpenInventory().getTopInventory())) {
            return;
        }
        try {
            nms.updateTitle(viewer, title);
        } catch (LinkageError | RuntimeException e) {
            nms = null;
            logger.log(Level.WARNING, "Titles cannot move on this version of the server, everything else works", e);
        }
    }

    /** The durability bar of the arrow shows the progress, without any resource pack. */
    private ItemStack arrow(int percent) {
        ItemStack arrow = ItemStack.of(Material.ARROW);
        arrow.editMeta(Damageable.class, meta -> {
            if (percent == 0) {
                meta.setHideTooltip(true);
                return;
            }
            meta.itemName(Component.text(percent + " %"));
            meta.setMaxStackSize(1);
            meta.setMaxDamage(101);
            meta.setDamage(101 - percent);
        });
        return arrow;
    }
}
