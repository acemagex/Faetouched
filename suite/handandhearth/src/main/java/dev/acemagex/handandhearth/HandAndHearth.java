package dev.acemagex.handandhearth;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Hand and Hearth's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(HandAndHearth.MOD_ID)
public final class HandAndHearth {

    public static final String MOD_ID = "handandhearth";
    private static final Logger LOG = LogUtils.getLogger();

    public HandAndHearth(final ModContainer container) {
        LOG.info("Hand and Hearth {} loaded", container.getModInfo().getVersion());
    }
}
