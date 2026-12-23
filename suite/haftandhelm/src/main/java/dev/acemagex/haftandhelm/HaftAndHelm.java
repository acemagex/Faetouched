package dev.acemagex.haftandhelm;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Haft and Helm's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(HaftAndHelm.MOD_ID)
public final class HaftAndHelm {

    public static final String MOD_ID = "haftandhelm";
    private static final Logger LOG = LogUtils.getLogger();

    public HaftAndHelm(final ModContainer container) {
        LOG.info("Haft and Helm {} loaded", container.getModInfo().getVersion());
    }
}
