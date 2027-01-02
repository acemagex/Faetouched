package dev.acemagex.wicket;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.room.Room;
import dev.acemagex.wicket.start.Launch;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import org.slf4j.Logger;

/** Wicket's entry on both sides. On a server it does nothing, unless that server is the castle's own, which the game started. */
@Mod(Wicket.MOD_ID)
public final class Wicket {

    public static final String MOD_ID = "wicket";
    private static final Logger LOG = LogUtils.getLogger();

    public Wicket(final IEventBus modBus, final ModContainer container) {
        LOG.info("Wicket {} loaded", container.getModInfo().getVersion());
        final String castle = System.getProperty(Launch.CASTLE);
        if (castle != null && FMLEnvironment.dist == Dist.DEDICATED_SERVER) Room.listen(modBus, java.nio.file.Path.of(castle), System.getProperty(Launch.NAME, ""));
    }
}
