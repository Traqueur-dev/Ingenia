package fr.traqueur.ingenia.api;

import fr.traqueur.ingenia.internal.loader.Fields;
import fr.traqueur.ingenia.internal.machine.Blueprint;
import fr.traqueur.ingenia.internal.machine.CustomBlock;
import fr.traqueur.ingenia.internal.machine.Machines;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.Material;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.MemoryConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.inventory.ItemStack;

import java.io.IOException;
import java.nio.charset.MalformedInputException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Function;
import java.util.function.Predicate;

/** Reads a file with the same builder as the code. */
final class MachineReader {

    private record Result(ItemStack item, double chance) {}

    private record Recipe(Predicate<ItemStack> input, Job job) {}

    private final Machines machines;
    private final Map<String, Function<ConfigurationSection, Processor>> processors = new HashMap<>();

    MachineReader(Machines machines) {
        this.machines = machines;
    }

    void registerProcessor(String name, Function<ConfigurationSection, Processor> processor) {
        processors.put(name, processor);
    }

    Blueprint read(MachineBuilder builder, Path path) throws IOException {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.options().pathSeparator('\0');   // a dot can be a letter of a drawing
        try {
            yaml.loadFromString(Files.readString(path));
        } catch (MalformedInputException e) {
            throw new IllegalArgumentException("is not written in UTF-8");
        } catch (InvalidConfigurationException e) {
            throw new IllegalArgumentException("is not valid YAML: " + e.getMessage());
        }
        Fields file = Fields.of(yaml);
        item(file, builder);
        structure(file.part("structure"), builder);
        menu(file.part("menu"), builder);
        Fields fuel = file.part("fuel");
        for (String name : fuel.names()) {
            builder.fuel(material(fuel, name, name), fuel.integer(name).orElseThrow());
        }
        Processor processor = processor(file);
        file.end();
        return builder.build(processor);
    }

    private void item(Fields file, MachineBuilder builder) {
        Object value = file.value("item").orElseThrow(() -> file.wrong("item", "is missing"));
        if (!Fields.isPart(value)) {
            builder.item(file.needed("item"));
            return;
        }
        Fields item = file.part("item", value);
        String block = item.needed("block");
        Optional<Component> name = item.text("name").map(MachineReader::format);
        List<Component> lore = item.texts("lore").stream().map(MachineReader::format).toList();
        item.end();
        builder.item(block, stack -> stack.editMeta(meta -> {
            name.ifPresent(meta::itemName);
            if (!lore.isEmpty()) {
                meta.lore(lore);
            }
        }));
    }

    /** Without the italics that the game adds to a lore. */
    private static Component format(String text) {
        return MiniMessage.miniMessage().deserialize(text).decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    private void structure(Fields structure, MachineBuilder builder) {
        List<List<String>> layers = new ArrayList<>();
        for (Object layer : structure.list("layers")) {
            if (!(layer instanceof List<?> rows)) {
                throw structure.wrong("layers", "each layer must be a list of rows");
            }
            layers.add(rows.stream().map(String::valueOf).toList());
        }
        Fields parts = structure.part("parts");
        Map<Character, List<String>> blocks = new HashMap<>();
        for (String letter : parts.names()) {
            blocks.put(parts.letter(letter), parts.texts(letter));
        }
        boolean effect = structure.bool("effect").orElse(true);
        Object model = structure.value("model").orElse(null);
        String modelName = null;
        double modelScale = 1;
        if (model != null && Fields.isPart(model)) {
            Fields part = structure.part("model", model);
            modelName = part.needed("name");
            modelScale = part.decimal("scale").orElse(1.0);
            part.end();
        } else if (model != null) {
            modelName = structure.needed("model");
        }
        structure.end();
        if (layers.isEmpty() && !structure.names().isEmpty()) {
            throw structure.wrong("layers", "is missing");
        }
        builder.structure(layers, blocks, effect, modelName, modelScale);
    }

    private void menu(Fields menu, MachineBuilder builder) {
        menu.text("title").ifPresent(builder::title);
        builder.layout(menu.texts("layout").toArray(String[]::new));
        Fields decor = menu.part("decor");
        for (String letter : decor.names()) {
            builder.decor(decor.letter(letter), material(decor, letter, decor.needed(letter)));
        }
        Fields slots = menu.part("slots");
        for (String letter : slots.names()) {
            Fields slot = slots.part(letter);
            String name = slot.needed("name");
            slot.text("item").ifPresentOrElse(
                    item -> builder.slot(slots.letter(letter), name, material(slot, "item", item)),
                    () -> builder.slot(slots.letter(letter), name));
            slot.end();
        }
        builder.progressBar(menu.texts("progress-bar").toArray(String[]::new));
        Fields arrow = menu.part("arrow");
        builder.arrow(arrow.texts("item").toArray(String[]::new));
        builder.arrowModel(arrow.texts("model").toArray(String[]::new));
        arrow.integer("custom-model-data").ifPresent(builder::arrowModelData);
        arrow.end();
        menu.integer("refresh").ifPresent(builder::refresh);
        menu.end();
    }

    private Processor processor(Fields file) {
        Optional<String> name = file.text("processor");
        List<Object> recipes = file.list("recipes");
        Fields options = file.part("options");
        if (name.isPresent() == !recipes.isEmpty()) {
            throw new IllegalArgumentException("either recipes or a processor is needed");
        }
        if (name.isEmpty()) {
            if (!options.names().isEmpty()) {
                throw file.wrong("options", "is only for a processor");
            }
            List<Recipe> read = new ArrayList<>();
            for (int i = 0; i < recipes.size(); i++) {
                read.add(recipe(file.part("recipes." + (i + 1), recipes.get(i))));
            }
            return new RecipeProcessor(read);
        }
        Function<ConfigurationSection, Processor> processor = processors.get(name.get());
        if (processor == null) {
            throw file.wrong("processor", "'" + name.get() + "' does not exist");
        }
        Map<String, Object> values = new HashMap<>();
        options.names().forEach(option -> values.put(option, options.value(option).orElseThrow()));
        return processor.apply(new MemoryConfiguration().createSection("options", values));
    }

    private Recipe recipe(Fields recipe) {
        Object input = recipe.value("input").orElseThrow(() -> recipe.wrong("input", "is missing"));
        int amount = 1;
        String name;
        if (Fields.isPart(input)) {
            Fields part = recipe.part("input", input);
            name = part.needed("item");
            amount = part.integer("amount").orElse(1);
            part.end();
        } else {
            name = recipe.needed("input");
        }
        List<Result> results = recipe.list("results").stream().map(result -> result(recipe, result)).toList();
        if (results.isEmpty()) {
            throw recipe.wrong("results", "is missing");
        }
        int ticks = recipe.integer("ticks").orElseThrow(() -> recipe.wrong("ticks", "is missing"));
        recipe.end();
        return new Recipe(input(recipe, name), new Job(amount, ticks, machine -> roll(results)));
    }

    private Predicate<ItemStack> input(Fields recipe, String name) {
        ItemStack example = stack(recipe, "input", name);
        CustomBlock custom = machines.customBlock(name);
        return custom == null ? item -> item.getType() == example.getType() : item -> custom.hook().matches(custom.id(), item);
    }

    private Result result(Fields recipe, Object value) {
        if (!Fields.isPart(value)) {
            return new Result(stack(recipe, "results", value.toString()), 1);
        }
        Fields part = recipe.part("results", value);
        ItemStack item = stack(part, "item", part.needed("item")).asQuantity(part.integer("amount").orElse(1));
        double chance = part.decimal("chance").orElse(1.0);
        part.end();
        if (item.isEmpty() || item.getAmount() > item.getMaxStackSize()) {
            throw part.wrong("amount", "must be between 1 and " + item.getMaxStackSize());
        }
        if (!(chance > 0 && chance <= 1)) {
            throw part.wrong("chance", "must be more than 0, and 1 at most");
        }
        return new Result(item, chance);
    }

    private static List<ItemStack> roll(List<Result> results) {
        return results.stream().filter(result -> ThreadLocalRandom.current().nextDouble() < result.chance())
                .map(Result::item).toList();
    }

    private ItemStack stack(Fields fields, String field, String name) {
        try {
            return machines.item(name);
        } catch (IllegalArgumentException e) {
            throw fields.wrong(field, e.getMessage());
        }
    }

    private static Material material(Fields fields, String field, String name) {
        Material material = Material.matchMaterial(name);
        if (material == null || !material.isItem()) {
            throw fields.wrong(field, "'" + name + "' does not exist");
        }
        return material;
    }

    record RecipeProcessor(List<Recipe> recipes) implements Processor {

        @Override
        public boolean accepts(ItemStack item) {
            return recipes.stream().anyMatch(recipe -> recipe.input().test(item));
        }

        /** The first one with enough items: the same item can have a recipe for one and a recipe for ten. */
        @Override
        public Optional<Job> next(ItemStack input, Machine machine) {
            return recipes.stream()
                    .filter(recipe -> recipe.input().test(input) && recipe.job().consumed() <= input.getAmount())
                    .map(Recipe::job).findFirst();
        }
    }
}
