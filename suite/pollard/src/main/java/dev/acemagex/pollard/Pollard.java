package dev.acemagex.pollard;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Pollard's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(Pollard.MOD_ID)
public final class Pollard {

    public static final String MOD_ID = "pollard";
    private static final Logger LOG = LogUtils.getLogger();

    public Pollard(final ModContainer container) {
        LOG.info("Pollard {} loaded", container.getModInfo().getVersion());
    }
}
