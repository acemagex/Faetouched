package dev.acemagex.instinct;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Instinct's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(Instinct.MOD_ID)
public final class Instinct {

    public static final String MOD_ID = "instinct";
    private static final Logger LOG = LogUtils.getLogger();

    public Instinct(final ModContainer container) {
        LOG.info("Instinct {} loaded", container.getModInfo().getVersion());
    }
}
