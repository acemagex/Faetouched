package dev.acemagex.cotter;

import com.mojang.logging.LogUtils;
import com.simibubi.create.api.effect.OpenPipeEffectHandler;
import dev.acemagex.cotter.pipe.GasOutlet;
import dev.acemagex.cotter.pipe.PipeEnds;
import dev.acemagex.cotter.pipe.PipeRules;
import dev.acemagex.cotter.test.Rows;
import dev.acemagex.heddle.api.TestSwitch;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

/** Cotter's entry on both sides: what stands between the suite and Create (docs/index.md). */
@Mod(Cotter.MOD_ID)
public final class Cotter {

    public static final String MOD_ID = "cotter";
    private static final Logger LOG = LogUtils.getLogger();

    public Cotter(final IEventBus modBus, final ModContainer container) {
        modBus.addListener(FMLCommonSetupEvent.class, e -> e.enqueueWork(() -> OpenPipeEffectHandler.REGISTRY.registerProvider(new GasOutlet())));
        NeoForge.EVENT_BUS.addListener(AddReloadListenerEvent.class, e -> e.addListener(new PipeRules.Loader()));
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() instanceof ServerLevel level) PipeEnds.tick(level);
        });
        if (TestSwitch.on()) Rows.register(modBus);
        LOG.info("Cotter {} loaded", container.getModInfo().getVersion());
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
