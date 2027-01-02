package dev.acemagex.effluvia;

import com.mojang.logging.LogUtils;
import dev.acemagex.effluvia.api.EffluviaApi;
import dev.acemagex.effluvia.gear.GearTypes;
import dev.acemagex.effluvia.land.PocketFeature;
import dev.acemagex.effluvia.rig.RigCommand;
import dev.acemagex.effluvia.test.TestClouds;
import dev.acemagex.effluvia.world.ApiBackend;
import dev.acemagex.effluvia.world.ChunkTables;
import dev.acemagex.effluvia.world.GasData;
import dev.acemagex.effluvia.world.GasMedium;
import dev.acemagex.effluvia.world.GasService;
import dev.acemagex.effluvia.world.SharedData;
import dev.acemagex.effluvia.world.Gradings;
import dev.acemagex.heddle.api.RegisterHeddleEvent;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.slf4j.Logger;

/** Effluvia's entry on both sides: the api's backend, the data files, the chunk's gas table and the service that runs the gas. It registers no block of its own. */
@Mod(Effluvia.MOD_ID)
public final class Effluvia {

    public static final String MOD_ID = "effluvia";
    private static final Logger LOG = LogUtils.getLogger();

    /** {@code -Deffluvia.test=true}: two test clouds and {@code /effluvia test} are added. Off in every other world. */
    private static final boolean TEST = Boolean.getBoolean("effluvia.test");

    public Effluvia(final IEventBus modBus, final ModContainer container) {
        ChunkTables.register(modBus);
        GearTypes.register(modBus);
        PocketFeature.register(modBus);
        Gradings.load(id -> ModList.get().isLoaded(id));
        EffluviaApi.install(new ApiBackend(GasService.INSTANCE));
        GasService.INSTANCE.register();
        modBus.addListener(RegisterHeddleEvent.class, GasMedium::register);
        modBus.addListener(RegisterHeddleEvent.class, SharedData::register);
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new GasData(e.getRegistryAccess())));
        NeoForge.EVENT_BUS.addListener(RegisterCommandsEvent.class, e -> {
            GasData.register(e.getDispatcher());
            RigCommand.register(e.getDispatcher());
        });
        if (TEST) {
            TestClouds.register(modBus);
            LOG.warn("Effluvia: -Deffluvia.test=true: the test clouds and /effluvia test are added");
        }
        LOG.info("Effluvia {} loaded", container.getModInfo().getVersion());
    }
}
