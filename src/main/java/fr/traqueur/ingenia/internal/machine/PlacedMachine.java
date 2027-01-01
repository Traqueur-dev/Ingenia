package fr.traqueur.ingenia.internal.machine;

import fr.traqueur.ingenia.api.Job;
import fr.traqueur.ingenia.api.Machine;
import fr.traqueur.ingenia.api.MachineState;
import fr.traqueur.ingenia.api.MachineType;
import fr.traqueur.ingenia.internal.menu.Layout;
import fr.traqueur.ingenia.internal.menu.Placeholders;
import fr.traqueur.ingenia.internal.store.MachineData;
import fr.traqueur.ingenia.internal.store.SlotCache;
import fr.traqueur.ingenia.internal.store.StoredItem;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.BiConsumer;

/** A machine in a loaded chunk. Its menu is its inventory: there is only one, shared by its viewers. */
public final class PlacedMachine implements Machine, InventoryHolder {

    /** Between two looks at a structure, for the changes that have no event. */
    private static final int STRUCTURE_CHECK = 100;

    /** A work, and the item it was started for. */
    private record Running(Job job, ItemStack input) {}

    private final Blueprint blueprint;
    private final Block block;
    private final Scheduler scheduler;
    private final Structures structures;
    private final BiConsumer<Machine, List<ItemStack>> onComplete;
    private final Inventory inventory;
    private final Map<String, Integer> positions = new LinkedHashMap<>();
    private final List<Integer> inputs;
    private final List<Integer> outputs;

    private final Running[] running;
    private final ItemStack[] sources;   // the item each progress comes from
    private final int[] elapsed;
    private Map<String, ItemStack> chosen = Map.of();   // what the works were started with, in the free slots
    private final List<ItemStack> pending = new ArrayList<>();   // results that do not fit yet
    private final List<ItemStack> completed = new ArrayList<>();   // results not told to the host yet
    private int direction = Structures.NONE;
    private int fuel;
    private long last;
    private MachineState state = MachineState.IDLE;

    private @Nullable Map<String, Integer> reserved;   // only while the results are computed
    private boolean failed;
    private boolean removed;
    private boolean built;   // a block has changed here since the last look at the structure

    private final SlotCache slotCache = new SlotCache();
    private final SlotCache sourceCache = new SlotCache();
    private final SlotCache pendingCache = new SlotCache();

    public PlacedMachine(Blueprint blueprint, Block block, Scheduler scheduler, Structures structures,
                         BiConsumer<Machine, List<ItemStack>> onComplete) {
        this.blueprint = blueprint;
        this.block = block;
        this.scheduler = scheduler;
        this.structures = structures;
        this.onComplete = onComplete;
        this.inputs = blueprint.layout().positions(Layout.Kind.INPUT);
        this.outputs = blueprint.layout().positions(Layout.Kind.OUTPUT);
        int works = blueprint.layout().works();
        this.running = new Running[works];
        this.sources = new ItemStack[works];
        this.elapsed = new int[works];

        List<Layout.Slot> slots = blueprint.layout().slots();
        String title = Placeholders.fill(blueprint.title(), blueprint.progressBar(), values());
        this.inventory = Bukkit.createInventory(this, slots.size(), MiniMessage.miniMessage().deserialize(title));
        for (int slot = 0; slot < slots.size(); slot++) {
            if (slots.get(slot).kind().holdsItems()) {
                positions.put(slots.get(slot).name(), slot);
            } else if (slots.get(slot).kind() == Layout.Kind.DECOR) {
                ItemStack decor = ItemStack.of(blueprint.decor().get(slots.get(slot).letter()));
                decor.editMeta(meta -> meta.setHideTooltip(true));
                inventory.setItem(slot, decor);
            }
        }
    }

    // ---- The work

    /** Goes forward until now. Returns the tick of the next visit, or NEVER to sleep. */
    long run(long now) {
        // Nothing has changed between two visits: all this time was worked
        int worked = worked(now);
        last = now;
        boolean changed = !chosen.equals(chosen());
        for (int input = 0; input < running.length; input++) {
            advance(input, worked, changed);
        }
        chosen = chosen();
        boolean wasBuilt = built;
        built = false;
        if (!structures.check(this, wasBuilt)) {
            return sleep(MachineState.INCOMPLETE);   // the progress stays
        }
        if (!storePending()) {
            return sleep(MachineState.FULL);
        }
        int active = startJobs();
        if (active == 0) {
            return sleep(MachineState.IDLE);
        }
        if (blueprint.fuels().isEmpty()) {
            return work(now + shortestWork());
        }
        return refuel(active)
                ? work(now + Math.min(shortestWork(), fuel / active))
                : sleep(MachineState.NO_FUEL);   // the progress stays
    }

    private int worked(long now) {
        return state == MachineState.RUNNING ? (int) (now - last) : 0;
    }

    /** The free slots, without the amounts: adding a few more items changes nothing. */
    private Map<String, ItemStack> chosen() {
        Map<String, ItemStack> items = new HashMap<>();
        for (String slot : blueprint.freeSlots()) {
            ItemStack item = present(slot);
            if (item != null) {
                items.put(slot, item.asOne());
            }
        }
        return items;
    }

    private void advance(int input, int worked, boolean changed) {
        Running current = running[input];
        if (current == null) {
            if (changed) {
                reset(input);   // a progress restored for other items
            }
            return;
        }
        if (!blueprint.fuels().isEmpty()) {
            fuel -= worked;   // each busy input burns its share
        }
        ItemStack item = inputItem(input);
        if (changed || item == null || !item.isSimilar(current.input()) || item.getAmount() < current.job().consumed()) {
            reset(input);   // the item was taken or swapped
        } else if ((elapsed[input] += worked) >= current.job().ticks()) {
            finish(input, current.job());
        }
    }

    /** All or nothing: what can fail comes before what consumes. */
    private void finish(int input, Job job) {
        Map<String, Integer> taken = new HashMap<>();
        List<ItemStack> results;
        reserved = taken;
        try {
            results = job.results().apply(this).stream()   // the only roll
                    .filter(item -> !item.isEmpty())
                    .map(ItemStack::clone)
                    .toList();
        } finally {
            reserved = null;
        }
        taken.forEach((slot, amount) -> present(slot).subtract(amount));
        inputItem(input).subtract(job.consumed());
        reset(input);
        pending.addAll(results);
        completed.addAll(results);
        failed = false;
    }

    @Override
    public @Nullable ItemStack item(String slot) {
        checkSlot(slot);
        ItemStack item = present(slot);
        return item == null ? null : item.clone();
    }

    private void checkSlot(String slot) {
        if (!positions.containsKey(slot)) {
            throw new IllegalArgumentException("no slot named '" + slot + "'");
        }
    }

    @Override
    public boolean take(String slot, int amount) {
        if (reserved == null) {
            throw new IllegalStateException("take can only be called while the results of a job are computed");
        }
        checkSlot(slot);
        ItemStack item = present(slot);
        int already = reserved.getOrDefault(slot, 0);
        if (amount < 1 || item == null || item.getAmount() - already < amount) {
            return false;
        }
        reserved.put(slot, already + amount);
        return true;
    }

    /** Puts the waiting results in the outputs. False when some of them do not fit. */
    private boolean storePending() {
        pending.replaceAll(item -> put(outputs, item));
        pending.removeIf(ItemStack::isEmpty);
        return pending.isEmpty();
    }

    private int startJobs() {
        int active = 0;
        for (int input = 0; input < running.length; input++) {
            ItemStack item = inputItem(input);
            if (running[input] == null) {
                // After a restart, the progress is only worth for the item it comes from
                if (item == null || !item.isSimilar(sources[input])) {
                    reset(input);
                }
                if (item != null && (inputs.isEmpty() || blueprint.processor().accepts(item))) {
                    start(input, item);
                }
            }
            if (running[input] != null) {
                active++;
            }
        }
        return active;
    }

    private void start(int input, ItemStack item) {
        blueprint.processor().next(item.clone(), this)
                .filter(job -> job.consumed() <= item.getAmount())
                .ifPresent(job -> {
                    sources[input] = item.asOne();
                    running[input] = new Running(job, sources[input]);
                });
    }

    /** One unit of fuel per busy input and per tick. */
    private boolean refuel(int active) {
        while (fuel < active) {
            ItemStack item = present("fuel");
            Integer ticks = item == null ? null : blueprint.fuels().get(item.getType());
            if (ticks == null) {
                return false;
            }
            Material rest = item.getType().getCraftingRemainingItem();   // the bucket of the lava
            item.subtract(1);
            fuel += ticks;
            if (rest != null) {
                pending.add(ItemStack.of(rest));
            }
        }
        storePending();
        return true;
    }

    private void reset(int input) {
        running[input] = null;
        sources[input] = null;
        elapsed[input] = 0;
    }

    private int shortestWork() {
        int shortest = Integer.MAX_VALUE;
        for (int input = 0; input < running.length; input++) {
            if (running[input] != null) {
                shortest = Math.min(shortest, running[input].job().ticks() - elapsed[input]);
            }
        }
        return shortest;
    }

    private long sleep(MachineState reason) {
        state = reason;
        return Scheduler.NEVER;
    }

    private long work(long next) {
        state = MachineState.RUNNING;
        return blueprint.structure() == null ? next : Math.min(next, last + STRUCTURE_CHECK);
    }

    void notifyCompleted() {
        if (!completed.isEmpty()) {
            List<ItemStack> results = completed.stream().map(ItemStack::clone).toList();
            completed.clear();
            onComplete.accept(this, results);
        }
    }

    /** Returns true for the first failure since the last work done. */
    boolean fail() {
        state = MachineState.ERROR;
        boolean first = !failed;
        failed = true;
        return first;
    }

    void markRemoved() {
        removed = true;
    }

    public boolean isRemoved() {
        return removed;
    }

    // ---- The items

    /** A shift-click: the fuel goes to the fuel, the rest where it is accepted. Returns what does not fit. */
    public ItemStack insert(ItemStack item) {
        List<Integer> targets = new ArrayList<>();
        for (Layout.Kind kind : List.of(Layout.Kind.FUEL, Layout.Kind.NAMED, Layout.Kind.INPUT)) {
            for (int slot : blueprint.layout().positions(kind)) {
                if (blueprint.accepts(slot, item)) {
                    targets.add(slot);
                }
            }
        }
        ItemStack rest = put(targets, item);
        wake();
        return rest;
    }

    /** One item from a hopper, to the least filled slot that takes it: the inputs share the work. */
    public boolean insertOne(ItemStack item) {
        for (Layout.Kind kind : List.of(Layout.Kind.FUEL, Layout.Kind.NAMED, Layout.Kind.INPUT)) {
            int target = -1;
            int least = item.getMaxStackSize();
            for (int slot : blueprint.layout().positions(kind)) {
                ItemStack present = inventory.getItem(slot);
                int amount = present == null ? 0 : present.getAmount();
                if (amount < least && (present == null || present.isSimilar(item)) && blueprint.accepts(slot, item)) {
                    target = slot;
                    least = amount;
                }
            }
            if (target >= 0) {
                inventory.setItem(target, item.asQuantity(least + 1));
                wake();
                return true;
            }
        }
        return false;
    }

    /** What a hopper can take, not copies. */
    public List<ItemStack> outputs() {
        return outputs.stream().map(inventory::getItem).filter(Objects::nonNull).toList();
    }

    @Override
    public ItemStack takeOutput(int amount) {
        if (amount < 1) {
            throw new IllegalArgumentException("amount must be at least 1");
        }
        if (removed || outputs().isEmpty()) {
            return ItemStack.empty();   // removed: its items are already saved or dropped
        }
        ItemStack output = outputs().getFirst();
        ItemStack taken = output.asQuantity(Math.min(amount, output.getAmount()));
        output.subtract(taken.getAmount());
        wake();
        return taken;
    }

    /** Fills the stacks already started, then the empty slots. Returns what does not fit. */
    private ItemStack put(List<Integer> slots, ItemStack item) {
        ItemStack rest = item.clone();
        for (int slot : slots) {
            ItemStack present = inventory.getItem(slot);
            if (present != null && present.isSimilar(rest)) {
                int moved = Math.clamp(present.getMaxStackSize() - present.getAmount(), 0, rest.getAmount());
                present.add(moved);
                rest.subtract(moved);
            }
        }
        for (int slot : slots) {
            if (!rest.isEmpty() && inventory.getItem(slot) == null) {
                int moved = Math.min(rest.getMaxStackSize(), rest.getAmount());
                inventory.setItem(slot, rest.asQuantity(moved));
                rest.subtract(moved);
            }
        }
        return rest;
    }

    private @Nullable ItemStack present(String slot) {
        Integer position = positions.get(slot);
        return position == null ? null : inventory.getItem(position);
    }

    /** Everything a player gets back when it is broken. */
    public List<ItemStack> contents() {
        List<ItemStack> contents = new ArrayList<>(items().values());
        contents.addAll(pending);
        return contents;
    }

    /** Without input, the only work always has the same empty item. */
    private @Nullable ItemStack inputItem(int input) {
        return inputs.isEmpty() ? ItemStack.empty() : inventory.getItem(inputs.get(input));
    }

    private Map<String, ItemStack> items() {
        Map<String, ItemStack> items = new HashMap<>();
        positions.forEach((name, slot) -> {
            ItemStack item = inventory.getItem(slot);
            if (item != null) {
                items.put(name, item);
            }
        });
        return items;
    }

    // ---- The save

    /** What to write now, with the progress made since the last visit. */
    public MachineData data() {
        Map<String, ItemStack> started = new HashMap<>();
        List<Integer> progress = new ArrayList<>();
        for (int input = 0; input < sources.length; input++) {
            progress.add(elapsed(input));
            if (sources[input] != null && !sources[input].isEmpty()) {
                started.put("input." + input, sources[input]);
            }
        }
        Map<String, ItemStack> waiting = new HashMap<>();
        for (int index = 0; index < pending.size(); index++) {
            waiting.put(String.valueOf(index), pending.get(index));
        }
        return new MachineData(type().key(), direction, fuelLeft(), progress,
                sourceCache.update(started), slotCache.update(items()), pendingCache.update(waiting));
    }

    public void restore(MachineData data) {
        direction = data.direction();
        fuel = data.fuel();
        for (int input = 0; input < sources.length && input < data.progress().size(); input++) {
            StoredItem stored = data.sources().get("input." + input);
            if (stored != null) {
                sources[input] = stored.read();
                sourceCache.put("input." + input, sources[input], stored);
                elapsed[input] = data.progress().get(input);
            }
        }
        if (inputs.isEmpty() && !data.progress().isEmpty()) {
            sources[0] = ItemStack.empty();   // never written
            elapsed[0] = data.progress().getFirst();
        }
        data.slots().forEach((name, stored) -> {
            ItemStack item = stored.read();
            if (positions.containsKey(name)) {
                inventory.setItem(positions.get(name), item);
                slotCache.put(name, item, stored);
            } else {
                pending.add(item);   // its slot has been removed from the menu
            }
        });
        data.pending().values().forEach(stored -> pending.add(stored.read()));
        chosen = chosen();
    }

    // ---- What others read

    private int elapsed(int input) {
        return elapsed[input] + (running[input] == null ? 0 : worked(scheduler.now()));
    }

    private int fuelLeft() {
        if (blueprint.fuels().isEmpty()) {
            return 0;
        }
        int active = 0;
        for (Running current : running) {
            active += current == null ? 0 : 1;
        }
        return Math.max(0, fuel - active * worked(scheduler.now()));
    }

    public Placeholders.Values values() {
        double[] progress = new double[running.length];
        int[] left = new int[running.length];
        for (int input = 0; input < running.length; input++) {
            if (running[input] != null) {
                progress[input] = progress(input);
                left[input] = Math.max(0, running[input].job().ticks() - elapsed(input));
            }
        }
        return new Placeholders.Values(progress, left, fuelLeft());
    }

    @Override
    public double progress(int input) {
        Running current = running[input];
        return current == null ? 0 : Math.min(1, (double) elapsed(input) / current.job().ticks());
    }

    @Override
    public @Nullable ItemStack input(int input) {
        ItemStack item = inputItem(input);
        return item == null || item.isEmpty() ? null : item.clone();
    }

    int direction() {
        return direction;
    }

    void setDirection(int direction) {
        this.direction = direction;
    }

    public void wake() {
        scheduler.wake(this);
    }

    /** It is placed, or a block has changed around it: not a start, a chunk that loads or a file read again. */
    void wakeBuilt() {
        built = true;
        wake();
    }

    @Override
    public MachineState state() {
        return state;
    }

    @Override
    public MachineType type() {
        return blueprint;
    }

    @Override
    public Location location() {
        return block.getLocation();
    }

    @Override
    public Inventory getInventory() {
        return inventory;
    }

    public Blueprint blueprint() {
        return blueprint;
    }

    public Block block() {
        return block;
    }
}
