package fr.traqueur.ingenia.api;

import fr.traqueur.ingenia.internal.machine.Blueprint;
import fr.traqueur.ingenia.internal.machine.CustomBlock;
import fr.traqueur.ingenia.internal.machine.Machines;
import fr.traqueur.ingenia.internal.menu.Arrow;
import fr.traqueur.ingenia.internal.structure.Cover;
import fr.traqueur.ingenia.internal.structure.Pattern;
import fr.traqueur.ingenia.internal.structure.Structure;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.inventory.ItemStack;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Function;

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
    private Consumer<ItemStack> itemChange = item -> {};
    private String title = "";
    private Drawing drawing = new Drawing();
    private List<String> layout = List.of();
    private List<String> progressBar = List.of();
    private List<String> arrowItems = List.of();
    private List<String> arrowModels = List.of();
    private @Nullable Integer arrowModelData;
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
        return item(name, item -> {});
    }

    MachineBuilder item(String name, Consumer<ItemStack> change) {
        this.itemName = name;
        this.itemChange = change;
        return this;
    }

    /**
     * Adds blocks around the machine, which then only works once they are all there. The structure can be built in the
     * four directions.
     *
     * @param drawing draws at least one layer, then gives at least one letter
     * @return this builder
     */
    public MachineBuilder structure(Function<StructureBuilder, StructureBuilder.Complete> drawing) {
        this.drawing = new Drawing();
        drawing.apply(this.drawing);
        return this;
    }

    /** The same from a file, where anything can be missing. */
    MachineBuilder structure(List<List<String>> layers, Map<Character, List<String>> parts, boolean effect,
                             @Nullable String model, double modelScale) {
        this.drawing = new Drawing();
        this.drawing.layers.addAll(layers);
        this.drawing.parts.putAll(parts);
        this.drawing.effect = effect;
        this.drawing.model = model;
        this.drawing.modelScale = modelScale;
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
     * The other letters are given by {@link #decor} and {@link #slot(char, String, Material)}.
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
     * Names a slot for the items that {@link Processor#accepts(String, ItemStack)} lets in, read by {@link Machine#item}.
     * When its item is put, taken or swapped, the works start again.
     *
     * @param letter the letter, once in the layout
     * @param name   such as {@code parent}
     * @return this builder
     */
    public MachineBuilder slot(char letter, String name) {
        this.slots.put(letter, new Blueprint.NamedSlot(name, null));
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
     * Gives the items of the {@code A} slot, instead of an arrow with a durability bar.
     *
     * @param items from empty to full, or a single one: {@code arrow}, or {@code nexo:arrow_1} with a {@link Hook}
     * @return this builder
     */
    public MachineBuilder arrow(String... items) {
        this.arrowItems = List.of(items);
        return this;
    }

    /**
     * Gives the item models of the {@code A} slot, which replace its durability bar.
     *
     * @param models from empty to full, or a single one that follows {@link #arrowModelData}
     * @return this builder
     */
    public MachineBuilder arrowModel(String... models) {
        this.arrowModels = List.of(models);
        return this;
    }

    /**
     * Writes the progress in the custom model data of the {@code A} slot, which replaces its durability bar.
     *
     * @param start the value at 0 %, which grows by 1 for each percent: 1000 goes from 1000 to 1100
     * @return this builder
     */
    public MachineBuilder arrowModelData(int start) {
        this.arrowModelData = start;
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
            Blueprint blueprint = build(processor);
            machines.register(blueprint);
            return blueprint;
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Machine " + key + ": " + e.getMessage(), e);
        }
    }

    Blueprint build(Processor processor) {
        if (processor instanceof RecipeProcessor || processor instanceof MachineReader.RecipeProcessor) {
            slots.values().stream().filter(slot -> slot.item() == null).findAny().ifPresent(slot -> {
                throw new IllegalArgumentException("slot: '" + slot.name() + "' needs an item, or a processor");
            });
        }
        if ((processor instanceof RecipeProcessor || processor instanceof MachineReader.RecipeProcessor)
                && layout.stream().noneMatch(row -> row.contains("I"))) {
            throw new IllegalArgumentException("layout: the recipes need at least one I");
        }
        CustomBlock custom = null;
        if (itemName != null) {
            item = named("item", itemName);
            itemChange.accept(item);
            custom = machines.customBlock(itemName);
        }
        return Blueprint.create(key, item, custom, structure(), title, layout, decor, slots, fuels, processor,
                progressBar, arrow(), refresh);
    }

    private Arrow arrow() {
        List<ItemStack> items = arrowItems.stream().map(name -> named("arrow", name)).toList();
        return new Arrow(items, arrowModels.stream().map(name -> model("arrow", name)).toList(), arrowModelData);
    }

    private static NamespacedKey model(String field, String name) {
        NamespacedKey model = NamespacedKey.fromString(name);
        if (model == null) {
            throw new IllegalArgumentException(field + ": '" + name + "' is not the name of a model");
        }
        return model;
    }

    private @Nullable Structure structure() {
        if (drawing.layers.isEmpty()) {
            return null;
        }
        Pattern pattern = Pattern.parse(drawing.layers, drawing.parts.keySet());
        Map<Character, List<Structure.Part>> read = new HashMap<>();
        drawing.parts.forEach((letter, names) -> read.put(letter, names.stream().map(this::part).toList()));
        if (read.values().stream().anyMatch(List::isEmpty)) {
            throw new IllegalArgumentException("structure: each letter needs at least one block");
        }
        Cover cover = drawing.model == null ? null : new Cover(model("structure", drawing.model), drawing.modelScale);
        return new Structure(pattern, read, drawing.effect, cover);
    }

    private Structure.Part part(String name) {
        ItemStack item = named("structure", name);
        CustomBlock custom = machines.customBlock(name);
        if (custom != null) {
            return new Structure.Part(custom::matches, item);
        }
        if (!item.getType().isBlock()) {
            throw new IllegalArgumentException("structure: '" + name + "' is not a block");
        }
        return new Structure.Part(block -> block.getType() == item.getType(), item);
    }

    private ItemStack named(String field, String name) {
        try {
            return machines.item(name);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException(field + ": " + e.getMessage());
        }
    }

    private static final class Drawing implements StructureBuilder.Layers, StructureBuilder.Complete {

        private final List<List<String>> layers = new ArrayList<>();
        private final Map<Character, List<String>> parts = new HashMap<>();
        private boolean effect = true;
        private @Nullable String model;
        private double modelScale;

        @Override
        public StructureBuilder.Layers layer(String... rows) {
            layers.add(List.of(rows));
            return this;
        }

        @Override
        public StructureBuilder.Complete part(char letter, Material block, Material... others) {
            return part(letter, name(block), Arrays.stream(others).map(Drawing::name).toArray(String[]::new));
        }

        @Override
        public StructureBuilder.Complete part(char letter, String block, String... others) {
            List<String> blocks = new ArrayList<>(List.of(block));
            blocks.addAll(List.of(others));
            parts.put(letter, blocks);
            return this;
        }

        @Override
        public StructureBuilder.Complete effect(boolean shown) {
            this.effect = shown;
            return this;
        }

        @Override
        public StructureBuilder.Complete model(String model, double scale) {
            this.model = model;
            this.modelScale = scale;
            return this;
        }

        private static String name(Material block) {
            return block.getKey().toString();
        }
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
