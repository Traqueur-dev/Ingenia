package fr.traqueur.ingenia.internal.loader;

import org.bukkit.plugin.Plugin;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.CodeSource;
import java.util.Comparator;
import java.util.List;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/** Finds the files of a plugin, and copies the ones of its jar the first time. */
public final class MachineFiles {

    private final Plugin plugin;
    private final Path root;

    public MachineFiles(Plugin plugin) {
        this.plugin = plugin;
        this.root = plugin.getDataFolder().toPath().toAbsolutePath().normalize();
    }

    /** The files of the folder and its subfolders, always in the same order. */
    public List<Path> folder(String path) throws IOException {
        Path folder = root.resolve(path).normalize();
        if (Files.notExists(folder)) {
            Files.createDirectories(folder);
            copyDefaults(path);
        }
        if (!Files.isDirectory(folder)) {
            throw new IOException("is not a folder");
        }
        try (Stream<Path> files = Files.walk(folder)) {
            return files.filter(file -> Files.isRegularFile(file) && isYaml(file.toString()))
                    .sorted(Comparator.comparing(this::name)).toList();
        }
    }

    /** The path from the folder of the plugin, to show it. */
    public String name(Path file) {
        return (file.startsWith(root) ? root.relativize(file) : file).toString().replace(File.separatorChar, '/');
    }

    private static boolean isYaml(String file) {
        return file.endsWith(".yml") || file.endsWith(".yaml");
    }

    private void copyDefaults(String path) throws IOException {
        CodeSource source = plugin.getClass().getProtectionDomain().getCodeSource();
        File jar;
        try {
            jar = source == null || source.getLocation() == null ? null : new File(source.getLocation().toURI());
        } catch (URISyntaxException | IllegalArgumentException e) {
            return;
        }
        if (jar == null || !jar.isFile()) {
            return;
        }
        String prefix = path.replace(File.separatorChar, '/').replaceAll("/+$", "") + "/";
        List<String> names;
        try (JarFile content = new JarFile(jar)) {
            names = content.stream().map(entry -> entry.getName())
                    .filter(name -> name.startsWith(prefix) && isYaml(name)).toList();
        }
        for (String name : names) {
            Path target = root.resolve(name).normalize();
            try (InputStream content = plugin.getResource(name)) {
                if (content != null && target.startsWith(root)) {
                    Files.createDirectories(target.getParent());
                    Files.copy(content, target);
                }
            }
        }
    }
}
