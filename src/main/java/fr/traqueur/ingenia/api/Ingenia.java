package fr.traqueur.ingenia.api;

import fr.traqueur.ingenia.internal.machine.Machines;
import org.bukkit.NamespacedKey;
import org.bukkit.block.Block;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.function.Function;

/** The machines of one plugin. Create it in {@code onEnable}, close it in {@code onDisable}. */
public final class Ingenia {

    private final Plugin plugin;
    private final Machines machines;
    private final MachineReader reader;

    private Ingenia(Plugin plugin) {
        this.plugin = plugin;
        this.machines = new Machines(plugin);
        this.reader = new MachineReader(machines);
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
     * Adds the items and blocks of another plugin, written {@code name:id}. It replaces the hook of the same name.
     *
     * @param hook the hook
     */
    public void registerHook(Hook hook) {
        machines.registerHook(hook);
    }

    /**
     * Adds a code that the files can use, with {@code processor: name}.
     *
     * @param name      its name in the files
     * @param processor receives the {@code options} of the file, and gives the processor of this machine
     */
    public void registerProcessor(String name, Function<ConfigurationSection, Processor> processor) {
        reader.registerProcessor(name, processor);
    }

    /**
     * Creates a loader of machine files. Register the hooks and the processors before.
     *
     * @return the loader
     */
    public MachineLoader createLoader() {
        return new MachineLoader(plugin, machines, reader);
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
     * Returns the machine of a block. The walls of a structure have none.
     *
     * @param block the block
     * @return the machine, or null when there is none, or when it is not loaded. Ask again rather than keep it
     */
    public @Nullable Machine at(Block block) {
        return machines.at(block);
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
