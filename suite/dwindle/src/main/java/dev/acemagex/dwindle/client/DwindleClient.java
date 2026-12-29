package dev.acemagex.dwindle.client;

import dev.acemagex.dwindle.Dwindle;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ComputeFovModifierEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Dwindle's client half: the camera. The rest of it is in the mixins. */
@Mod(value = Dwindle.MOD_ID, dist = Dist.CLIENT)
public final class DwindleClient {

    public DwindleClient() {
        // first, since the others multiply what stands there
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, ComputeFovModifierEvent.class, Eyes::widens);
    }
}
