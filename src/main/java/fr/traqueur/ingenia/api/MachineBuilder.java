package fr.traqueur.ingenia.api;

import fr.traqueur.ingenia.internal.machine.Blueprint;
import fr.traqueur.ingenia.internal.machine.CustomBlock;
import fr.traqueur.ingenia.internal.machine.Machines;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Describes a machine. The options work in any order, then comes its work: {@link #recipe} or {@link #processor}. Only
 * then can it be registered.
 */
public final class MachineBuilder {

    private final Machines machines;
    private final NamespacedKey key;
    private final Map<Character, Material> decor = new HashMap<>();
    private final Map<Character, Blueprint.NamedSlot> slots = new HashMap<>();
    private final Map<Material, Integer> fuels = new HashMap<>();
    private ItemStack item = ItemStack.empty();
    private @Nullable String itemName;
    private String title = "";
    private List<String> layout = List.of();
    private List<String> progressBar = List.of();
    private int refresh = 4;

    MachineBuilder(Machines machines, NamespacedKey key) {
        this.machines = machines;
        this.key = key;
    }

    /**
     * Gives the item to place. Its material is the block of the machine.
     *
     * @param item a block, with the name and the lore you want
     * @return this builder
     */
    public MachineBuilder item(ItemStack item) {
        this.item = item;
        this.itemName = null;
        return this;
    }

    /**
     * Gives the block by its name: {@code lodestone}, or {@code nexo:centrifuge} with a {@link Hook}.
     *
     * @param name the name of the block, often from your configuration
     * @return this builder
     */
    public MachineBuilder item(String name) {
        this.itemName = name;
        return this;
    }

    /**
     * Gives the title of the menu, in MiniMessage. It follows the progress with {@code %progress%},
     * {@code %progress-bar%}, {@code %time-left%} and {@code %fuel%}.
     *
     * @param title the title
     * @return this builder
     */
    public MachineBuilder title(String title) {
        this.title = title;
        return this;
    }

    /**
     * Draws the menu: {@code I} input, {@code O} output, {@code F} fuel, {@code A} progress arrow, a space for nothing.
     * The other letters are given by {@link #decor} and {@link #slot}.
     *
     * @param rows one to six rows of nine letters
     * @return this builder
     */
    public MachineBuilder layout(String... rows) {
        this.layout = List.of(rows);
        return this;
    }

    /**
     * Gives the item shown for a letter.
     *
     * @param letter the letter
     * @param item   such as a glass pane
     * @return this builder
     */
    public MachineBuilder decor(char letter, Material item) {
        this.decor.put(letter, item);
        return this;
    }

    /**
     * Names a slot for one item, read by {@link Machine#take}.
     *
     * @param letter the letter, once in the layout
     * @param name   such as {@code bottle}
     * @param item   the only item it takes
     * @return this builder
     */
    public MachineBuilder slot(char letter, String name, Material item) {
        this.slots.put(letter, new Blueprint.NamedSlot(name, item));
        return this;
    }

    /**
     * Makes the machine burn fuel from its {@code F} slot. Without any fuel, it works on its own. Each busy input burns
     * its share: six inputs burn six times faster.
     *
     * @param item  the fuel
     * @param ticks how long one item lasts
     * @return this builder
     */
    public MachineBuilder fuel(Material item, int ticks) {
        this.fuels.put(item, ticks);
        return this;
    }

    /**
     * Gives the images of {@code %progress-bar%}.
     *
     * @param images from empty to full, often characters of a resource pack
     * @return this builder
     */
    public MachineBuilder progressBar(String... images) {
        this.progressBar = List.of(images);
        return this;
    }

    /**
     * Changes the ticks between two updates of the progress, 4 by default.
     *
     * @param ticks at least 1
     * @return this builder
     */
    public MachineBuilder refresh(int ticks) {
        this.refresh = ticks;
        return this;
    }

    /**
     * Turns one item into others. For your own items or chances, use {@link #processor} instead.
     *
     * @param input   the item to put in
     * @param ticks   the duration
     * @param results what comes out
     * @return the last step, which takes other recipes
     */
    public Recipes recipe(Material input, int ticks, ItemStack... results) {
        return new Recipes(this).recipe(input, ticks, results);
    }

    /**
     * Gives your own code, instead of recipes.
     *
     * @param processor what goes in, and the work it gives
     * @return the last step
     */
    public Ready processor(Processor processor) {
        return () -> add(processor);
    }

    private MachineType add(Processor processor) {
        try {
            CustomBlock custom = itemName == null ? null : machines.customBlock(itemName);
            Blueprint blueprint = Blueprint.create(
                    key, itemName == null ? item : named(itemName, custom), custom, title, layout, decor, slots, fuels, processor, progressBar, refresh);
            machines.register(blueprint);
            return blueprint;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Machine " + key + ": " + e.getMessage(), e);
        }
    }

    private static ItemStack named(String name, @Nullable CustomBlock custom) {
        Material material = custom == null ? Material.matchMaterial(name) : null;
        ItemStack item = custom != null ? custom.hook().item(custom.id())
                : material != null && material.isItem() ? ItemStack.of(material) : null;
        if (item == null || item.isEmpty()) {
            throw new IllegalArgumentException("item: '" + name + "' does not exist");
        }
        return item;
    }

    /** A machine that knows its work. */
    public interface Ready {

        /**
         * Adds the machine. Those already in the worlds start again.
         *
         * @return the type, to get its item
         * @throws IllegalArgumentException when there is a mistake, with what to fix
         */
        MachineType register();
    }

    /** A machine made of recipes. */
    public static final class Recipes implements Ready {

        private final MachineBuilder builder;
        private final Map<Material, Job> jobs = new HashMap<>();

        private Recipes(MachineBuilder builder) {
            this.builder = builder;
        }

        /**
         * Adds another recipe.
         *
         * @param input   the item to put in
         * @param ticks   the duration
         * @param results what comes out
         * @return this step
         */
        public Recipes recipe(Material input, int ticks, ItemStack... results) {
            List<ItemStack> items = List.of(results);
            this.jobs.put(input, new Job(1, ticks, machine -> items));
            return this;
        }

        @Override
        public MachineType register() {
            return builder.add(new RecipeProcessor(Map.copyOf(jobs)));
        }
    }

    private record RecipeProcessor(Map<Material, Job> jobs) implements Processor {

        @Override
        public boolean accepts(ItemStack item) {
            return jobs.containsKey(item.getType());
        }

        @Override
        public Optional<Job> next(ItemStack input, Machine machine) {
            return Optional.ofNullable(jobs.get(input.getType()));
        }
    }
}
