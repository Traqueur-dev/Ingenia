package fr.traqueur.testplugin;

import fr.traqueur.ingenia.api.Ingenia;
import fr.traqueur.ingenia.api.MachineType;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** The incubator of the README: an egg gives a chick, with coal. */
public final class TestPlugin extends JavaPlugin {

    private Ingenia ingenia;
    private MachineType incubator;

    @Override
    public void onEnable() {
        ItemStack item = ItemStack.of(Material.SMOOTH_STONE);
        item.editMeta(meta -> meta.itemName(Component.text("Incubator")));

        ingenia = Ingenia.create(this);
        incubator = ingenia.machine("incubator")
                .item(item)
                .title("<gold>Incubator</gold> %progress% %")
                .layout("#########",
                        "#I#A#OOO#",
                        "#F#######")
                .decor('#', Material.GRAY_STAINED_GLASS_PANE)
                .fuel(Material.COAL, 1600)
                .recipe(Material.EGG, 200, ItemStack.of(Material.CHICKEN_SPAWN_EGG))
                .register();
    }

    @Override
    public void onDisable() {
        ingenia.close();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player player) {
            player.give(incubator.item());
        }
        return true;
    }
}
