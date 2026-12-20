package dev.acemagex.tendon;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Tendon's entry on both sides. Everything it does is in its client half, {@code dev.acemagex.tendon.client}. */
@Mod(Tendon.MOD_ID)
public final class Tendon {

    public static final String MOD_ID = "tendon";
    private static final Logger LOG = LogUtils.getLogger();

    public Tendon(final ModContainer container) {
        LOG.info("Tendon {} loaded", container.getModInfo().getVersion());
    }
}
