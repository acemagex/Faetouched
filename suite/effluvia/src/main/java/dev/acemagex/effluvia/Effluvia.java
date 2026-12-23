package dev.acemagex.effluvia;

import com.mojang.logging.LogUtils;
import dev.acemagex.effluvia.api.EffluviaApi;
import dev.acemagex.effluvia.cloud.CloudBlock;
import dev.acemagex.effluvia.test.TestClouds;
import dev.acemagex.effluvia.world.ChunkTables;
import dev.acemagex.effluvia.world.GasData;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/** Effluvia's entry on both sides: the api's backend, the data files and the chunk's gas table. It registers no block of its own. */
@Mod(Effluvia.MOD_ID)
public final class Effluvia {

    public static final String MOD_ID = "effluvia";
    private static final Logger LOG = LogUtils.getLogger();

    /** {@code -Deffluvia.test=true}: two test clouds and {@code /effluvia test} are added. Off in every other world. */
    private static final boolean TEST = Boolean.getBoolean("effluvia.test");

    public Effluvia(final IEventBus modBus, final ModContainer container) {
        ChunkTables.register(modBus);
        EffluviaApi.install(CloudBlock::new);
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new GasData(e.getRegistryAccess())));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> GasData.register(e.getDispatcher()));
        if (TEST) {
            TestClouds.register(modBus);
            LOG.warn("Effluvia: -Deffluvia.test=true: the test clouds and /effluvia test are added");
        }
        LOG.info("Effluvia {} loaded", container.getModInfo().getVersion());
    }
}
