# Ingenia

[![CI](https://github.com/Traqueur-dev/Ingenia/actions/workflows/ci.yml/badge.svg)](https://github.com/Traqueur-dev/Ingenia/actions/workflows/ci.yml)
[![License: MIT](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
![Java 21+](https://img.shields.io/badge/Java-21%2B-orange)
![Paper 1.21.4+](https://img.shields.io/badge/Paper-1.21.4%2B-green)

**Custom machines for Paper plugins: any block, a menu, fuel, progress and storage.**

You say what goes in and what comes out. Ingenia takes care of the block, the menu, the time and the save. It is a
library inside your plugin, not a plugin to install.

[![A 25-second demo: an egg becomes a chicken spawn egg in ten lines of Java, then the elite centrifuge of MoreBees is built and spins six honeycombs at once](docs/media/ingenia.jpg)](https://github.com/Traqueur-dev/Ingenia/raw/main/docs/media/ingenia.mp4)

[Watch the 25-second demo](https://github.com/Traqueur-dev/Ingenia/raw/main/docs/media/ingenia.mp4)

## Example

An egg gives a chicken spawn egg in ten seconds, with coal:

```java
public final class MyPlugin extends JavaPlugin {

    private Ingenia ingenia;

    @Override
    public void onEnable() {
        ingenia = Ingenia.create(this);

        MachineType incubator = ingenia.machine("incubator")
                .item(ItemStack.of(Material.SMOOTH_STONE))       // placing it creates the machine
                .title("<gold>Incubator</gold> %progress% %")
                .layout("#########",
                        "#I#A#OOO#",                             // I input, A arrow, O output
                        "#F#######")                             // F fuel
                .decor('#', Material.GRAY_STAINED_GLASS_PANE)
                .fuel(Material.COAL, 1600)
                .recipe(Material.EGG, 200, ItemStack.of(Material.CHICKEN_SPAWN_EGG))
                .register();

        // player.give(incubator.item());
    }

    @Override
    public void onDisable() {
        ingenia.close();                                         // saves everything
    }
}
```

For your own items and chances, replace `.recipe(...)` with `.processor(new MyProcessor())`: see
[Machines](docs/machines.md#the-processor).

## Installation

Put the library in your jar with the [Shadow](https://gradleup.com/shadow/) plugin, always relocated: two plugins can
then use two versions.

```kotlin
dependencies {
    implementation("dev.traqueur.ingenia:core:1.1.0")
}

tasks.shadowJar {
    relocate("fr.traqueur.ingenia", "my.plugin.libs.ingenia")
    manifest {
        attributes["paperweight-mappings-namespace"] = "mojang"   // skips a useless conversion by Paper
    }
}
```

Or let Paper download it at startup, with a `PluginLoader` declared as `loader` in your `paper-plugin.yml`:

```java
public final class MyLoader implements PluginLoader {

    @Override
    public void classloader(PluginClasspathBuilder classpath) {
        MavenLibraryResolver libraries = new MavenLibraryResolver();
        libraries.addRepository(new RemoteRepository.Builder(
                "central", "default", "https://maven-central.storage-download.googleapis.com/maven2").build());
        libraries.addDependency(new Dependency(new DefaultArtifact("dev.traqueur.ingenia:core:1.1.0"), null));
        classpath.addLibrary(libraries);
    }
}
```

This address is the mirror of Maven Central that Paper asks plugins to use.

## What it does

- **A block that is safe as a chest.** Pistons, endermen and fire cannot take it. Broken or blown up, it drops its content.
- **A menu shared by the players**, with its rules for each click, and a title that follows the progress.
- **Several inputs at once**, with time or fuel.
- **Several blocks** if you want: a structure around the machine, with the missing blocks shown to the player.
- **Machines in YAML** as well as in Java, read again without a restart.
- **Any block**, even the one of Nexo, Oraxen or ItemsAdder, with a small [hook](docs/machines.md#the-block) of yours.
- **Hoppers**, in both directions, without anything to write.
- **Machines that sleep.** A work of 200 ticks costs one visit, not 200.
- **A save in the chunk**, progress included, without any file or database.
- **Failures that stay small.** If your code fails, one machine stops, nothing is consumed and the others go on.

## Documentation

- [Machines](docs/machines.md): the menu, the recipes, your own processor, the fuel.
- [Machine files](docs/files.md): the same machines in YAML.
- [Behaviour](docs/behaviour.md): what happens to the block, the save, and the limits.

## Contributing

`./gradlew build` compiles everything, runs the tests and checks the Javadoc. `./gradlew :test-plugin:runServer` starts a
Paper server with the machines of `test-plugin`, in Java and in YAML: `/incubator`. Gradle needs a Java 21 and a Java 25.

What depends on the version of the game is behind `NmsAdapter`, with one module per family of versions:

| Module | Versions |
|---|---|
| `nms/v1_21` | 1.21.4 to 1.21.11 |
| `nms/v26` | 26.x |

For a new one, copy a module, add it to `settings.gradle.kts` and `build.gradle.kts`, and choose it in
`NmsAdapter.module`.

## License

[MIT](LICENSE)
