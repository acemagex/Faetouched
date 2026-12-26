package dev.acemagex.gobo.client;

import dev.acemagex.gobo.Gobo;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.RegisterClientCommandsEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Gobo's client half: its command. Photon and LDLib2 find its elements by their annotations. */
@Mod(value = Gobo.MOD_ID, dist = Dist.CLIENT)
public final class GoboClient {

    public GoboClient() {
        NeoForge.EVENT_BUS.addListener(RegisterClientCommandsEvent.class, e -> GoboCommand.register(e.getDispatcher()));
    }
}
