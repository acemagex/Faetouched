package dev.acemagex.trellis;

import com.mojang.logging.LogUtils;
import dev.acemagex.trellis.core.world.TrellisEvents;
import dev.acemagex.trellis.core.world.TrellisRegistry;
import dev.acemagex.trellis.wiring.TrellisWiring;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Trellis's entry point. Internal: Trellis has no public api yet (its {@code api} package is empty). The garden's
 * rules are in {@code dev.acemagex.trellis.core.rules}, plain Java; their data readers in {@code core.data}; what needs
 * the game in {@code core.world}; the client half is {@code dev.acemagex.trellis.client.TrellisClient}, a {@code @Mod} of
 * its own for the client dist. Only {@code dev.acemagex.trellis.wiring} names Stint, which plays a garden as a live
 * session (0.2.0, segment 9b).
 */
@Mod(Trellis.MOD_ID)
public final class Trellis {

    public static final String MOD_ID = "trellis";
    /** The test switch, beside Heddle's, Knack's and Stint's: the test host and {@code /trellis test}. */
    public static final boolean TEST = Boolean.getBoolean("trellis.test");
    private static final Logger LOG = LogUtils.getLogger();

    public Trellis(final IEventBus modBus, final ModContainer container) {
        TrellisRegistry.register(modBus);
        TrellisEvents.register(modBus);
        TrellisWiring.register(modBus);
        // the line tools/suite.js server looks for in each mod's load
        LOG.info("Trellis {} loaded{}", container.getModInfo().getVersion(), TEST ? " (test switch on)" : "");
    }

    public static ResourceLocation id(final String path) {
        return ResourceLocation.fromNamespaceAndPath(MOD_ID, path);
    }
}
