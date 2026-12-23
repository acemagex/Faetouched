package dev.acemagex.helve;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Helve's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(Helve.MOD_ID)
public final class Helve {

    public static final String MOD_ID = "helve";
    private static final Logger LOG = LogUtils.getLogger();

    public Helve(final ModContainer container) {
        LOG.info("Helve {} loaded", container.getModInfo().getVersion());
    }
}
