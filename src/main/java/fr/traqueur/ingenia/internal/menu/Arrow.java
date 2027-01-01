package fr.traqueur.ingenia.internal.menu;

import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.Damageable;
import org.bukkit.inventory.meta.components.CustomModelDataComponent;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/**
 * The item that shows the progress. With nothing given, it is an arrow with a durability bar, which needs no resource
 * pack.
 *
 * @param items     from empty to full, or nothing for an arrow
 * @param models    from empty to full, or nothing to keep the model of the item
 * @param modelData the custom model data at 0 %, which then grows by 1 for each percent, or null to leave it
 */
public record Arrow(List<ItemStack> items, List<NamespacedKey> models, @Nullable Integer modelData) {

    public ItemStack at(int percent) {
        ItemStack arrow = items.isEmpty() ? ItemStack.of(Material.ARROW) : step(items, percent).asOne();
        arrow.editMeta(meta -> {
            if (percent == 0) {
                meta.setHideTooltip(true);
            } else {
                meta.displayName(null);
                meta.itemName(Component.text(percent + " %"));
            }
            if (!models.isEmpty()) {
                meta.setItemModel(step(models, percent));
            }
            if (modelData != null) {
                CustomModelDataComponent data = meta.getCustomModelDataComponent();
                data.setFloats(List.of((float) (modelData + percent)));
                meta.setCustomModelDataComponent(data);
            }
            if (hasBar() && percent > 0 && meta instanceof Damageable bar) {
                bar.setMaxStackSize(1);
                bar.setMaxDamage(101);
                bar.setDamage(101 - percent);
            }
        });
        return arrow;
    }

    /** The bar would hide the images of a resource pack. */
    private boolean hasBar() {
        return items.isEmpty() && models.isEmpty() && modelData == null;
    }

    static <T> T step(List<T> steps, int percent) {
        return steps.get(Math.min(steps.size() - 1, percent * steps.size() / 100));
    }
}
