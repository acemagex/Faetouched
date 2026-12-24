package dev.acemagex.cotter;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Cotter's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(Cotter.MOD_ID)
public final class Cotter {

    public static final String MOD_ID = "cotter";
    private static final Logger LOG = LogUtils.getLogger();

    public Cotter(final ModContainer container) {
        if (container != null) throw new IllegalStateException("planted for a trial");
        LOG.info("Cotter {} loaded", container.getModInfo().getVersion());
    }
}
