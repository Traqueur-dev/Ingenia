package fr.traqueur.ingenia.internal.nms;

import net.kyori.adventure.text.Component;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.HumanEntity;

import java.util.Optional;

/** What needs the internal code of the game. There is one implementation per module of nms/. */
public interface NmsAdapter {

    /** Changes the title of the open menu, without closing it. */
    void updateTitle(HumanEntity viewer, Component title);

    /** False when the option {@code hopper.disable-move-event} of Paper hides the moves of the hoppers from plugins. */
    boolean showsHopperMoves(World world);

    /** The implementation for this server, or empty on a version that is not supported yet. */
    static Optional<NmsAdapter> load() {
        String module = module(Bukkit.getMinecraftVersion());
        if (module == null) {
            return Optional.empty();
        }
        try {
            // From the name of this package: it stays right when the library is relocated
            return Optional.of((NmsAdapter) Class.forName(NmsAdapter.class.getPackageName() + "." + module + ".NmsAdapterImpl")
                    .getDeclaredConstructor().newInstance());
        } catch (ReflectiveOperationException | LinkageError e) {
            return Optional.empty();
        }
    }

    /** The module for a version of the game, or null. */
    static String module(String version) {
        if (version.equals("1.21") || version.startsWith("1.21.")) {
            return "v1_21";
        }
        return version.startsWith("26.") ? "v26" : null;
    }
}
