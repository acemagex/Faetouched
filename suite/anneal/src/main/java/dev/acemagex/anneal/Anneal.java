package dev.acemagex.anneal;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Anneal's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(Anneal.MOD_ID)
public final class Anneal {

    public static final String MOD_ID = "anneal";
    private static final Logger LOG = LogUtils.getLogger();

    public Anneal(final ModContainer container) {
        LOG.info("Anneal {} loaded", container.getModInfo().getVersion());
    }
}
