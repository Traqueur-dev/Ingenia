package fr.traqueur.ingenia.api;

import fr.traqueur.ingenia.api.LoadReport.Failure;
import fr.traqueur.ingenia.internal.loader.MachineFiles;
import fr.traqueur.ingenia.internal.machine.Machines;
import org.bukkit.NamespacedKey;
import org.bukkit.plugin.Plugin;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Reads machines from YAML files. The name of a machine is the one of its file. A wrong file does not stop the others. */
public final class MachineLoader {

    private final Plugin plugin;
    private final Machines machines;
    private final MachineFiles files;
    private final MachineReader reader;
    private final Set<String> folders = new LinkedHashSet<>();
    private final Map<NamespacedKey, MachineType> loaded = new LinkedHashMap<>();

    MachineLoader(Plugin plugin, Machines machines, MachineReader reader) {
        this.plugin = plugin;
        this.machines = machines;
        this.files = new MachineFiles(plugin);
        this.reader = reader;
    }

    /**
     * Adds a folder, with its subfolders. When it does not exist, it is created with the files that the jar of the
     * plugin has at the same path.
     *
     * @param path the path from the folder of the plugin
     * @return this loader
     */
    public MachineLoader addFolder(String path) {
        this.folders.add(path);
        return this;
    }

    /**
     * Reads the files, the first time or again. The machines already in the worlds follow their new file, and keep their
     * items. When a file has become wrong, its machines stay as they were. When it is gone, they stop.
     *
     * @return what was loaded, and what was not. The problems are also written in the log
     */
    public LoadReport load() {
        List<Failure> failures = new ArrayList<>();
        Set<NamespacedKey> found = new HashSet<>();
        boolean everythingRead = true;
        for (String folder : folders) {
            try {
                for (Path file : files.folder(folder)) {
                    load(file, found, failures);
                }
            } catch (IOException e) {
                failures.add(new Failure(folder, e.getMessage()));
                everythingRead = false;   // its files are not gone
            }
        }
        for (NamespacedKey key : List.copyOf(loaded.keySet())) {
            if (everythingRead && !found.contains(key)) {
                loaded.remove(key);
                machines.unregister(key);
            }
        }
        failures.forEach(failure -> plugin.getLogger().warning("Machine not loaded, " + failure));
        plugin.getLogger().info(loaded.size() + " machines loaded.");
        return new LoadReport(List.copyOf(loaded.values()), List.copyOf(failures));
    }

    private void load(Path file, Set<NamespacedKey> found, List<Failure> failures) {
        String name = file.getFileName().toString().replaceFirst("\\.ya?ml$", "");
        try {
            NamespacedKey key = new NamespacedKey(plugin, name);
            if (!found.add(key)) {
                throw new IllegalArgumentException("another file has the same name");
            }
            var type = reader.read(new MachineBuilder(machines, key), file);
            if (loaded.containsKey(key)) {
                machines.replace(type);
            } else {
                machines.register(type);
            }
            loaded.put(key, type);
        } catch (IllegalArgumentException | IOException e) {
            failures.add(new Failure(files.name(file), e.getMessage()));
        } catch (RuntimeException | LinkageError e) {   // a hook or a processor of the host
            failures.add(new Failure(files.name(file), e.toString()));
        }
    }
}
