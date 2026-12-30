package perfliquid;

import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A third measuring mod, only for a run that asks for it (run.js --add): why a liquid waits for land. It writes to the log. */
@Mod("perfliquid")
public class PerfLiquid {
    public PerfLiquid() {
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Pre.class, e -> LiquidWatch.serverTickStart());
        NeoForge.EVENT_BUS.addListener(ServerTickEvent.Post.class, e -> LiquidWatch.serverTickEnd());
        NeoForge.EVENT_BUS.addListener(ServerStoppingEvent.class, e -> LiquidWatch.summary());
    }
}
