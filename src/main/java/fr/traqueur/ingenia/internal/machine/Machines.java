package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.api.Hook;
import fr.traqueur.ingenia.api.Machine;
import fr.traqueur.ingenia.api.MachineState;
import fr.traqueur.ingenia.internal.listener.BlockListener;
import fr.traqueur.ingenia.internal.listener.ChunkListener;
import fr.traqueur.ingenia.internal.listener.CustomBlockListener;
import fr.traqueur.ingenia.internal.listener.HopperListener;
import fr.traqueur.ingenia.internal.listener.MenuListener;
import fr.traqueur.ingenia.internal.listener.StructureListener;
import fr.traqueur.ingenia.internal.menu.Menus;
import fr.traqueur.ingenia.internal.nms.NmsAdapter;
import fr.traqueur.ingenia.internal.store.ChunkStore;
import fr.traqueur.ingenia.internal.store.MachineData;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.Material;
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
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.BiPredicate;
import java.util.logging.Level;
import java.util.logging.Logger;

/** The machines of the loaded chunks: how they appear, are saved and disappear. */
public final class Machines {

    private static final int STARTUP = 600;   // the plugins of the custom blocks can load them after the start

    private final Map<String, Hook> hooks = new HashMap<>();
    private final Map<NamespacedKey, Blueprint> types = new HashMap<>();
    private final Map<Block, PlacedMachine> placed = new HashMap<>();
    /** Data without a working machine: its type is not registered, or its block was replaced. Never modified. */
    private final Map<Block, MachineData> asleep = new HashMap<>();
    private final Map<PlacedMachine, MachineData> saved = new HashMap<>();
    /** Blocks that another plugin is placing, and the type of their item if it has one. */
    private final Map<Block, Optional<NamespacedKey>> placing = new HashMap<>();
    private final Set<NamespacedKey> reported = new HashSet<>();

    private final String namespace;
    private final Logger logger;
    private final ChunkStore store;
    private final Scheduler scheduler;
    private final @Nullable NmsAdapter nms;   // null on a version that is not supported yet
    private final Structures structures = new Structures(this::isAt);
    private final Ghosts ghosts;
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
        this.ghosts = new Ghosts(plugin);
        this.hoppers = new HopperListener(this);
        BlockListener blocks = new BlockListener(this);
        this.listeners = List.of(blocks, new CustomBlockListener(this, blocks), new ChunkListener(this, plugin), 
                new MenuListener(), new StructureListener(structures), hoppers);
        this.listeners.forEach(listener -> Bukkit.getPluginManager().registerEvents(listener, plugin));
        this.task = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 1, 1);
        for (World world : Bukkit.getWorlds()) {
            for (Chunk chunk : world.getLoadedChunks()) {
                load(chunk);
            }
        }
    }

    private void tick() {
        placeCustomBlocks();
        hoppers.tick();
        scheduler.tick();
        menus.tick(scheduler.now());
        ghosts.tick(scheduler.now());
        if (!asleep.isEmpty() && scheduler.now() > STARTUP) {
            reportMissingTypes();
        }
    }

    // ---- The types

    public void registerHook(Hook hook) {
        hooks.put(hook.name().toLowerCase(Locale.ROOT), hook);
    }

    /** The hook of a name such as {@code nexo:centrifuge}, or null for a name of the game. */
    public @Nullable CustomBlock customBlock(String name) {
        int colon = name.indexOf(':');
        String prefix = colon < 0 ? NamespacedKey.MINECRAFT : name.substring(0, colon).toLowerCase(Locale.ROOT);
        if (prefix.equals(NamespacedKey.MINECRAFT)) {
            return null;
        }
        Hook hook = hooks.get(prefix);
        if (hook == null) {
            throw new IllegalArgumentException("no hook is named '" + prefix + "'");
        }
        return new CustomBlock(hook, name.substring(colon + 1));
    }

    public void register(Blueprint type) {
        if (types.containsKey(type.key())) {
            throw new IllegalArgumentException("it is already registered");
        }
        for (Blueprint other : types.values()) {
            if (type.custom() != null && other.custom() != null && type.custom().isSame(other.custom())) {
                throw new IllegalArgumentException("item: this block is already the one of " + other.key());
            }
        }
        types.put(type.key(), type);
        reported.remove(type.key());
        Map.copyOf(asleep).forEach((block, data) -> {
            if (data.type().equals(type.key())) {
                start(block, data);
            }
        });
    }

    /** The machines already placed follow the new type, with their items. */
    public void replace(Blueprint type) {
        Blueprint old = types.remove(type.key());
        try {
            register(type);
        } catch (IllegalArgumentException e) {
            types.put(old.key(), old);
            throw e;
        }
        restart(type.key());
    }

    /** The machines already placed stop, with their items. */
    public void unregister(NamespacedKey type) {
        types.remove(type);
        restart(type);
    }

    private void restart(NamespacedKey type) {
        for (PlacedMachine machine : List.copyOf(placed.values())) {
            if (machine.type().key().equals(type)) {
                MachineData data = machine.data();
                stop(machine);
                placed.remove(machine.block());
                store.save(machine.block().getChunk(), machine.block(), data);
                start(machine.block(), data);
            }
        }
    }

    /** The item of a name such as {@code lodestone} or {@code nexo:ruby}. */
    public ItemStack item(String name) {
        CustomBlock custom = customBlock(name);
        Material material = custom == null ? Material.matchMaterial(name) : null;
        ItemStack item = custom != null ? custom.hook().item(custom.id())
                : material != null && material.isItem() ? ItemStack.of(material) : null;
        if (item == null || item.isEmpty()) {
            throw new IllegalArgumentException("'" + name + "' does not exist");
        }
        return item;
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
                logger.warning("Machines of type " + data.type() + " are stopped: this type is not registered."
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
        structures.loaded(chunk);
    }

    private void start(Block block, MachineData data) {
        asleep.put(block, data);
        Blueprint blueprint = types.get(data.type());
        if (blueprint == null) {
            return;
        }
        try {
            if (!blueprint.isOn(block)) {
                logger.warning("The block of the machine at " + block.getLocation() + " was replaced. Its content is"
                        + " kept, and drops when a block is placed or broken there.");
                return;
            }
            PlacedMachine machine = new PlacedMachine(blueprint, block, scheduler, structures, this::completed);
            machine.restore(data);
            asleep.remove(block);
            placed.put(block, machine);
            saved.put(machine, data);
            machine.wake();
        } catch (RuntimeException | LinkageError e) {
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
        if (!machine.blueprint().isOn(machine.block())) {   // WorldEdit, /setblock...
            stop(machine);
            placed.remove(machine.block());
            start(machine.block(), data);
        }
    }

    private void stop(PlacedMachine machine) {
        menus.close(machine);
        scheduler.remove(machine);
        structures.remove(machine);
        saved.remove(machine);
    }

    // ---- The blocks

    /** @param type the type of the item, or null when it is an ordinary one */
    public void place(Block block, @Nullable NamespacedKey type) {
        Blueprint blueprint = types.get(type);
        if (blueprint != null && blueprint.custom() == null) {
            create(block, blueprint);
        } else if (types.values().stream().anyMatch(known -> known.custom() != null)) {
            placing.put(block, Optional.ofNullable(type));
        }
    }

    /** One tick later: the other plugin can still cancel after the event. Its own item gives a machine too. */
    private void placeCustomBlocks() {
        Map<Block, Optional<NamespacedKey>> now = Map.copyOf(placing);
        placing.clear();
        now.forEach((block, item) -> {
            if (isAt(block) || !block.getWorld().isChunkLoaded(block.getX() >> 4, block.getZ() >> 4)) {
                return;
            }
            for (Blueprint blueprint : types.values()) {
                if (blueprint.custom() != null && (item.isEmpty() || item.get().equals(blueprint.key()))
                        && isOn(blueprint, block)) {
                    create(block, blueprint);
                    return;
                }
            }
        });
    }

    private boolean isOn(Blueprint blueprint, Block block) {
        try {
            return blueprint.isOn(block);
        } catch (RuntimeException | LinkageError e) {
            logger.log(Level.SEVERE, "The hook of " + blueprint.key() + " cannot read a block", e);
            return false;
        }
    }

    private void create(Block block, Blueprint blueprint) {
        PlacedMachine machine = new PlacedMachine(blueprint, block, scheduler, structures, this::completed);
        placed.put(block, machine);
        save(machine);   // from now on, the chunk knows it
        if (blueprint.structure() != null) {
            machine.wake();   // the walls can already be there
        }
    }

    public @Nullable PlacedMachine at(Block block) {
        return placed.get(block);
    }

    /** The machine of a block, or of a wall of its complete structure. */
    public @Nullable PlacedMachine owner(Block block) {
        PlacedMachine machine = placed.get(block);
        return machine != null ? machine : structures.owner(block);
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
        if (!canOpen.test(player, machine)) {
            return;
        }
        boolean complete = structures.check(machine);
        if (complete != (machine.state() != MachineState.INCOMPLETE)) {
            machine.wake();   // a change without event
        }
        if (complete) {
            menus.open(player, machine);
            return;
        }
        showMissing(player, machine);
        if (!machine.contents().isEmpty()) {
            menus.open(player, machine);   // its items are never locked
        }
    }

    private void showMissing(Player player, PlacedMachine machine) {
        Map<Block, ItemStack> items = new HashMap<>();
        structures.missing(machine).forEach((block, letter) ->
                items.put(block, machine.blueprint().structure().example(letter)));
        ghosts.show(player, items, scheduler.now());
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
        ghosts.close();
        asleep.clear();
    }
}
