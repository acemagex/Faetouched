package dev.acemagex.gobo;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Gobo's entry on both sides. It does nothing: all of Gobo is on the player's side, in {@code client.GoboClient}. */
@Mod(Gobo.MOD_ID)
public final class Gobo {

    public static final String MOD_ID = "gobo";
    private static final Logger LOG = LogUtils.getLogger();

    public Gobo(final ModContainer container) {
        LOG.info("Gobo {} loaded", container.getModInfo().getVersion());
    }
}
