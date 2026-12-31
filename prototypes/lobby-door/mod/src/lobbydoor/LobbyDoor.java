package lobbydoor;

import net.minecraft.network.protocol.game.ClientboundSetExperiencePacket;
import net.minecraft.network.protocol.game.ClientboundSetHealthPacket;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityInvulnerabilityCheckEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** Trial of the lobby world: the door between two living sessions. On the lobby's server it is the room, in the game the rest. */
@Mod("lobbydoor")
public final class LobbyDoor {
    public LobbyDoor(IEventBus bus, Dist dist) {
        if (dist == Dist.DEDICATED_SERVER) { LobbyRoom.listen(bus); return; }
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            // the first picture after the crossing shows these before the player's first tick would send them
            if (!(e.getEntity() instanceof ServerPlayer p) || !Sessions.isWaiting(p.server)) return;
            p.connection.send(new ClientboundSetHealthPacket(p.getHealth(), p.getFoodData().getFoodLevel(), p.getFoodData().getSaturationLevel()));
            p.connection.send(new ClientboundSetExperiencePacket(p.experienceProgress, p.totalExperience, p.experienceLevel));
        });
        NeoForge.EVENT_BUS.addListener((EntityInvulnerabilityCheckEvent e) -> { if (e.getEntity() instanceof ServerPlayer p && Sessions.isWaiting(p.server)) e.setInvulnerable(true); });
        NeoForge.EVENT_BUS.addListener((EntityTickEvent.Pre e) -> { if (e.getEntity() instanceof ServerPlayer p && Sessions.isWaiting(p.server)) e.setCanceled(true); });
        LobbyDoorClient.listen(bus);
    }

    /** The run with the whole pack, on both sides. */
    static boolean pack() { return "yes".equals(System.getenv("LOBBYDOOR_PACK")); }
    static java.nio.file.Path shared(String file) { return java.nio.file.Path.of(System.getenv("LOBBYDOOR_DIR"), file); }
}
