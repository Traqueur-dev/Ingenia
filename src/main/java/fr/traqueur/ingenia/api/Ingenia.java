package fr.traqueur.ingenia.api;

import fr.traqueur.ingenia.internal.machine.Machines;
import org.bukkit.NamespacedKey;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;

/** The machines of one plugin. Create it in {@code onEnable}, close it in {@code onDisable}. */
public final class Ingenia {

    private final Plugin plugin;
    private final Machines machines;

    private Ingenia(Plugin plugin) {
        this.plugin = plugin;
        this.machines = new Machines(plugin);
    }

    /**
     * Starts the machines of a plugin.
     *
     * @param plugin your plugin: the listeners, the task and the data are in its name
     * @return the library, for this plugin only
     */
    public static Ingenia create(Plugin plugin) {
        return new Ingenia(plugin);
    }

    /**
     * Adds the blocks of another plugin, for {@link MachineBuilder#item(String)}. It replaces the hook of the same name.
     *
     * @param hook the hook
     */
    public void registerHook(Hook hook) {
        machines.registerHook(hook);
    }

    /**
     * Starts a machine, ended by {@link MachineBuilder.Ready#register}.
     *
     * @param name its id. It is saved with the machines: do not change it
     * @return the builder
     */
    public MachineBuilder machine(String name) {
        return new MachineBuilder(machines, new NamespacedKey(plugin, name));
    }

    /**
     * Adds a code to run when a work ends, for example to call your own event. Called once per machine and per tick, with
     * the results of all the inputs that end together.
     *
     * @param listener receives the machine and a copy of the results
     */
    public void onComplete(BiConsumer<Machine, List<ItemStack>> listener) {
        machines.onComplete(listener);
    }

    /**
     * Decides who can open the machines, everyone by default. A click cancelled by another plugin is always refused.
     *
     * @param rule returns false to refuse
     */
    public void canOpen(BiPredicate<Player, Machine> rule) {
        machines.canOpen(rule);
    }

    /** Closes the menus, saves every machine and stops. Nothing happens the second time. */
    public void close() {
        machines.close();
    }
}
