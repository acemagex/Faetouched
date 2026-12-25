package dev.acemagex.snag;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Snag's entry on both sides. It does nothing: all of Snag's work is on the player's side, in {@code client.SnagClient}. */
@Mod(Snag.MOD_ID)
public final class Snag {

    public static final String MOD_ID = "snag";
    private static final Logger LOG = LogUtils.getLogger();

    public Snag(final ModContainer container) {
        LOG.info("Snag {} loaded", container.getModInfo().getVersion());
    }
}
