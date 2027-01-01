package fr.traqueur.ingenia.internal.loader;

import org.bukkit.configuration.ConfigurationSection;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/** The fields of a file, or of a part of it. A wrong value is refused with its field, and so is an unknown field. */
public final class Fields {

    private final String path;
    private final Map<String, Object> values = new LinkedHashMap<>();
    private final Set<String> read = new LinkedHashSet<>();

    private Fields(String path, Map<?, ?> values) {
        this.path = path;
        values.forEach((name, value) -> this.values.put(String.valueOf(name), value));
    }

    public static Fields of(ConfigurationSection file) {
        return new Fields("", file.getValues(false));
    }

    public IllegalArgumentException wrong(String field, String message) {
        return new IllegalArgumentException(path + field + ": " + message);
    }

    /** Refuses the fields that were never asked for: a typing mistake is never ignored. */
    public void end() {
        for (String field : values.keySet()) {
            if (!read.contains(field)) {
                throw wrong(field, "does not exist, the fields are: " + String.join(", ", read));
            }
        }
    }

    public Set<String> names() {
        return values.keySet();
    }

    public Optional<Object> value(String field) {
        read.add(field);
        return Optional.ofNullable(values.get(field));
    }

    public Optional<String> text(String field) {
        return value(field).map(value -> text(field, value));
    }

    private String text(String field, Object value) {
        if (value instanceof Map || value instanceof List || value instanceof ConfigurationSection) {
            throw wrong(field, "must be a text");
        }
        return value.toString();
    }

    public String needed(String field) {
        return text(field).orElseThrow(() -> wrong(field, "is missing"));
    }

    public Optional<Integer> integer(String field) {
        return value(field).map(value -> {
            if (value instanceof Integer number) {
                return number;
            }
            throw wrong(field, "must be a whole number, not '" + value + "'");
        });
    }

    public Optional<Boolean> bool(String field) {
        return value(field).map(value -> {
            if (value instanceof Boolean answer) {
                return answer;
            }
            throw wrong(field, "must be true or false, not '" + value + "'");
        });
    }

    public Optional<Double> decimal(String field) {
        return value(field).map(value -> {
            if (value instanceof Number number) {
                return number.doubleValue();
            }
            throw wrong(field, "must be a number, not '" + value + "'");
        });
    }

    /** A list, or a single value. */
    public List<Object> list(String field) {
        Object value = value(field).orElse(List.of());
        if (!(value instanceof List<?> list)) {
            return List.of(value);
        }
        if (list.stream().anyMatch(Objects::isNull)) {
            throw wrong(field, "has an empty value");
        }
        return List.copyOf(list);
    }

    public List<String> texts(String field) {
        return list(field).stream().map(value -> text(field, value)).toList();
    }

    /** The fields under a field, none when it is missing. */
    public Fields part(String field) {
        return part(field, value(field).orElse(Map.of()));
    }

    public Fields part(String field, Object value) {
        if (!isPart(value)) {
            throw wrong(field, "must have fields under it");
        }
        return new Fields(path + field + ".",
                value instanceof ConfigurationSection section ? section.getValues(false) : (Map<?, ?>) value);
    }

    public static boolean isPart(Object value) {
        return value instanceof Map || value instanceof ConfigurationSection;
    }

    /** A field whose name is a letter of a drawing. */
    public char letter(String field) {
        if (field.length() != 1) {
            throw wrong(field, "must be a single letter");
        }
        return field.charAt(0);
    }
}
