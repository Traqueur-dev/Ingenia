package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.api.Machine;
import fr.traqueur.ingenia.internal.listener.BlockListener;
import fr.traqueur.ingenia.internal.listener.ChunkListener;
import fr.traqueur.ingenia.internal.listener.HopperListener;
import fr.traqueur.ingenia.internal.listener.MenuListener;
import fr.traqueur.ingenia.internal.menu.Menus;
import fr.traqueur.ingenia.internal.nms.NmsAdapter;
import fr.traqueur.ingenia.internal.store.ChunkStore;
import fr.traqueur.ingenia.internal.store.MachineData;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.NamespacedKey;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.HandlerList;
import org.bukkit.event.Listener;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.Plugin;
import org.bukkit.scheduler.BukkitTask;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/** The machines of the loaded chunks: how they appear, are saved and disappear. */
public final class Machines {

    private final Map<NamespacedKey, Blueprint> types = new HashMap<>();
    private final Map<Block, PlacedMachine> placed = new HashMap<>();
    /** Data without a working machine: its type is not registered, or its block was replaced. Never modified. */
    private final Map<Block, MachineData> asleep = new HashMap<>();
    private final Map<PlacedMachine, MachineData> saved = new HashMap<>();
    private final Set<NamespacedKey> reported = new HashSet<>();

    private final String namespace;
    private final Logger logger;
    private final ChunkStore store;
    private final Scheduler scheduler;
    private final @Nullable NmsAdapter nms;   // null on a version that is not supported yet
    private final Menus menus;
    private final HopperListener hoppers;
    private final List<Listener> listeners;
    private final BukkitTask task;

    private BiConsumer<Machine, List<ItemStack>> onComplete = (machine, results) -> {};
    private BiPredicate<Player, Machine> canOpen = (player, machine) -> true;
    private boolean hoppersReported;
    private boolean closed;

    public Machines(Plugin plugin) {
        this.namespace = new NamespacedKey(plugin, "machine").getNamespace();
        this.logger = plugin.getLogger();
        this.store = new ChunkStore(plugin);
        this.scheduler = new Scheduler(this::save, logger);
        this.nms = NmsAdapter.load().orElse(null);
        if (nms == null) {
            logger.warning("Titles cannot move on Minecraft " + Bukkit.getMinecraftVersion() + ", everything else works");
        }
        this.menus = new Menus(nms, logger);
        this.hoppers = new HopperListener(this);
        this.listeners = List.of(new BlockListener(this), new ChunkListener(this, plugin), new MenuListener(),
                hoppers);
        this.listeners.forEach(listener -> Bukkit.getPluginManager().registerEvents(listener, plugin));
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                load(chunk);
            }
        }
    }

    private void tick() {
        hoppers.tick();
        scheduler.tick();
        menus.tick(scheduler.now());
        if (!asleep.isEmpty()) {
            reportMissingTypes();
        }
    }

    // ---- The types

    public void register(Blueprint type) {
        if (types.putIfAbsent(type.key(), type) != null) {
            throw new IllegalArgumentException("it is already registered");
        }
        Map.copyOf(asleep).forEach((block, data) -> {
            if (data.type().equals(type.key())) {
                start(block, data);
            }
        });
    }

    public @Nullable NamespacedKey typeOf(ItemStack item) {
        return Blueprint.typeOf(item, namespace);
    }

    public boolean isRegistered(NamespacedKey type) {
        return types.containsKey(type);
    }

    private void reportMissingTypes() {
        asleep.values().forEach(data -> {
            if (!types.containsKey(data.type()) && reported.add(data.type())) {
                logger.warning("Machines of type " + data.type() + " are stopped: this type does not exist any more."
                        + " Their content is kept.");
            }
        });
    }

    // ---- The chunks

    public void load(Chunk chunk) {
        for (Block block : store.blocks(chunk)) {
            store.load(chunk, block).ifPresentOrElse(data -> start(block, data), () -> logger.warning(
                    "The machine at " + block.getLocation() + " was saved by a more recent version, it is ignored"));
        }
    }

    private void start(Block block, MachineData data) {
        asleep.put(block, data);
        Blueprint blueprint = types.get(data.type());
        if (blueprint == null) {
            return;
        }
        if (block.getType() != blueprint.block()) {
            logger.warning("The block of the machine at " + block.getLocation() + " was replaced. Its content is kept,"
                    + " and drops when a block is placed or broken there.");
            return;
        }
        try {
            PlacedMachine machine = new PlacedMachine(blueprint, block, scheduler, this::completed);
            machine.restore(data);
            asleep.remove(block);
            placed.put(block, machine);
            saved.put(machine, data);
            machine.wake();
        } catch (RuntimeException e) {
            logger.log(Level.SEVERE, "The machine at " + block.getLocation() + " cannot be read, its data is kept", e);
        }
    }

    public void unload(Chunk chunk) {
        for (Block block : store.blocks(chunk)) {
            asleep.remove(block);
            PlacedMachine machine = placed.remove(block);
            if (machine != null) {
                stop(machine);
                store.save(chunk, block, machine.data());
            }
        }
    }

    /** Called after each visit. */
    private void save(PlacedMachine machine) {
        MachineData data = machine.data();
        if (!data.equals(saved.put(machine, data))) {
            store.save(machine.block().getChunk(), machine.block(), data);
        }
        if (machine.block().getType() != machine.blueprint().block()) {   // WorldEdit, /setblock...
            stop(machine);
            placed.remove(machine.block());
            start(machine.block(), data);
        }
    }

    private void stop(PlacedMachine machine) {
        menus.close(machine);
        scheduler.remove(machine);
        saved.remove(machine);
    }

    // ---- The blocks

    public void place(Block block, NamespacedKey type) {
        PlacedMachine machine = new PlacedMachine(types.get(type), block, scheduler, this::completed);
        placed.put(block, machine);
        save(machine);   // from now on, the chunk knows it
    }

    public @Nullable PlacedMachine at(Block block) {
        return placed.get(block);
    }

    /** True for a machine, working or not. */
    public boolean isAt(Block block) {
        return placed.containsKey(block) || asleep.containsKey(block);
    }

    /**
     * Removes the machine of a block and drops what it holds.
     *
     * @param withItem drops the machine too
     */
    public void release(Block block, boolean withItem) {
        List<ItemStack> drops = new ArrayList<>();
        PlacedMachine machine = placed.remove(block);
        MachineData data = asleep.remove(block);
        if (machine != null) {
            stop(machine);   // the menus first: their cursors go back to the players
            drops.addAll(machine.contents());
            if (withItem) {
                drops.add(machine.type().item());
            }
        } else if (data != null) {
            data.slots().values().forEach(stored -> drops.add(stored.read()));
            data.pending().values().forEach(stored -> drops.add(stored.read()));
        }
        store.delete(block);
        for (ItemStack drop : drops) {
            while (!drop.isEmpty()) {
                int amount = Math.min(drop.getAmount(), drop.getMaxStackSize());
                block.getWorld().dropItemNaturally(block.getLocation().toCenterLocation(), drop.asQuantity(amount));
                drop.subtract(amount);
            }
        }
    }

    public void open(Player player, PlacedMachine machine) {
        if (canOpen.test(player, machine)) {
            menus.open(player, machine);
        }
    }

    // ---- The hoppers

    /** Without their events, the hoppers would empty the menu, decoration included. */
    public boolean acceptsHoppers(World world) {
        if (nms == null || nms.showsHopperMoves(world)) {
            return true;
        }
        if (!hoppersReported) {
            hoppersReported = true;
            logger.warning("Hoppers do not work with machines in " + world.getName() + ": set hopper.disable-move-event"
                    + " to false in the configuration of Paper");
        }
        return false;
    }

    /** Runs a code that can fail for one machine only. */
    public void attempt(PlacedMachine machine, Runnable action) {
        scheduler.attempt(machine, action);
    }

    // ---- The host plugin

    private void completed(Machine machine, List<ItemStack> results) {
        onComplete.accept(machine, results);
    }

    public void onComplete(BiConsumer<Machine, List<ItemStack>> listener) {
        this.onComplete = this.onComplete.andThen(listener);
    }

    public void canOpen(BiPredicate<Player, Machine> rule) {
        this.canOpen = rule;
    }

    public void close() {
        if (closed) {
            return;
        }
        closed = true;
        task.cancel();
        listeners.forEach(HandlerList::unregisterAll);
        placed.forEach((block, machine) -> {
            stop(machine);
            store.save(block.getChunk(), block, machine.data());
        });
        placed.clear();
        asleep.clear();
    }
}
