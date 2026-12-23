package dev.acemagex.effluvia;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Effluvia's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(Effluvia.MOD_ID)
public final class Effluvia {

    public static final String MOD_ID = "effluvia";
    private static final Logger LOG = LogUtils.getLogger();

    public Effluvia(final ModContainer container) {
        LOG.info("Effluvia {} loaded", container.getModInfo().getVersion());
    }
}
