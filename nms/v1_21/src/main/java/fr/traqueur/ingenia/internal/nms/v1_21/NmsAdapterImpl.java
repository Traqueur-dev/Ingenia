package fr.traqueur.ingenia.internal.nms.v1_21;

import fr.traqueur.ingenia.internal.nms.NmsAdapter;
import io.papermc.paper.adventure.PaperAdventure;
import net.kyori.adventure.text.Component;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.bukkit.World;
import org.bukkit.craftbukkit.CraftWorld;
import org.bukkit.craftbukkit.entity.CraftPlayer;
import org.bukkit.entity.HumanEntity;

public final class NmsAdapterImpl implements NmsAdapter {

    @Override
    public void updateTitle(HumanEntity viewer, Component title) {
        var player = ((CraftPlayer) viewer).getHandle();
        AbstractContainerMenu menu = player.containerMenu;
        // The same window number: the client keeps its cursor
        player.connection.send(new ClientboundOpenScreenPacket(
                menu.containerId, menu.getType(), PaperAdventure.asVanilla(title)));
        menu.sendAllDataToRemote();
    }

    @Override
    public boolean showsHopperMoves(World world) {
        return !((CraftWorld) world).getHandle().paperConfig().hopper.disableMoveEvent;
    }
}
