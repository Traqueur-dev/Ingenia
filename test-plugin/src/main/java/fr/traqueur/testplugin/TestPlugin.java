package fr.traqueur.testplugin;

import fr.traqueur.ingenia.api.Ingenia;
import fr.traqueur.ingenia.api.MachineLoader;
import fr.traqueur.ingenia.api.MachineType;
import net.kyori.adventure.text.Component;
import org.bukkit.Material;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;

/** The incubator of the README, a faster one in several blocks, and the machines of the files. */
public final class TestPlugin extends JavaPlugin {

    private Ingenia ingenia;
    private MachineType incubator;
    private MachineType bigIncubator;
    private MachineLoader loader;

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

        ItemStack bigItem = ItemStack.of(Material.LODESTONE);
        bigItem.editMeta(meta -> meta.itemName(Component.text("Big incubator")));
        bigIncubator = ingenia.machine("big-incubator")
                .item(bigItem)
                .structure(structure -> structure
                        .layer("CCC", "CCC", "CCC")
                        .layer("CCC", "C C", "C@C")
                        .layer("CCC", "CCC", "CCC")
                        .part('C', Material.IRON_BLOCK, Material.GOLD_BLOCK))
                .title("<gold>Big incubator</gold> %progress% %")
                .layout("IIIIIIAF#",
                        "OOOOOOOOO")
                .decor('#', Material.GRAY_STAINED_GLASS_PANE)
                .fuel(Material.COAL, 1600)
                .recipe(Material.EGG, 50, ItemStack.of(Material.CHICKEN_SPAWN_EGG))
                .register();

        loader = ingenia.createLoader().addFolder("machines");
        loader.load();
    }

    @Override
    public void onDisable() {
        ingenia.close();
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (sender instanceof Player player) {
            player.give(incubator.item(), bigIncubator.item());
            loader.load().loaded().forEach(machine -> player.give(machine.item()));   // reads the files again
        }
        return true;
    }
}
