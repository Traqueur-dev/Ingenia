package fr.traqueur.ingenia.internal.loader;

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FieldsTest {

    private static Fields read(String text) {
        YamlConfiguration yaml = new YamlConfiguration();
        try {
            yaml.loadFromString(text);
        } catch (InvalidConfigurationException e) {
            throw new IllegalStateException(e);
        }
        return Fields.of(yaml);
    }

    private static void refused(String message, Runnable action) {
        assertEquals(message, assertThrows(IllegalArgumentException.class, action::run).getMessage());
    }

    @Test
    void oneValueIsAListOfOne() {
        assertEquals(List.of("a"), read("x: a").texts("x"));
        assertEquals(List.of("a", "2"), read("x: [a, 2]").texts("x"));
        assertEquals(List.of(), read("y: a").texts("x"));
    }

    @Test
    void aWrongValueGivesItsPath() {
        refused("menu.refresh: must be a whole number, not 'fast'", () -> read("menu: { refresh: fast }").part("menu").integer("refresh"));
        refused("structure.effect: must be true or false, not 'no'", () -> read("structure: { effect: 'no' }").part("structure").bool("effect"));
        refused("menu.title: must be a text", () -> read("menu: { title: [a] }").part("menu").text("title"));
        refused("menu: must have fields under it", () -> read("menu: a").part("menu"));
        refused("item: is missing", () -> read("a: b").needed("item"));
        refused("x: has an empty value", () -> read("x: [a, ~]").texts("x"));
    }

    @Test
    void anUnknownFieldIsRefused() {
        Fields fields = read("title: a\ntitel: b");
        fields.text("title");
        refused("titel: does not exist, the fields are: title", fields::end);
    }
}
