package fr.traqueur.ingenia.internal.listener;

import fr.traqueur.ingenia.internal.machine.Machines;
import org.bukkit.Chunk;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.event.world.WorldUnloadEvent;
import org.bukkit.plugin.Plugin;

/** A machine lives as long as its chunk. */
public final class ChunkListener implements Listener {

    private final Machines machines;
    private final Plugin plugin;

    public ChunkListener(Machines machines, Plugin plugin) {
        this.machines = machines;
        this.plugin = plugin;
    }

    @EventHandler
    public void onLoad(ChunkLoadEvent event) {
        machines.load(event.getChunk());
    }

    @EventHandler
    public void onUnload(ChunkUnloadEvent event) {
        machines.unload(event.getChunk());
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onWorldUnload(WorldUnloadEvent event) {
        for (Chunk chunk : event.getWorld().getLoadedChunks()) {
            machines.unload(chunk);
        }
    }

    /** For a host that forgets to close. */
    @EventHandler
    public void onDisable(PluginDisableEvent event) {
        if (event.getPlugin().equals(plugin)) {
            machines.close();
        }
    }
}
