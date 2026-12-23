package dev.acemagex.nock;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/** Nock's entry on both sides. An empty shell so far: it registers nothing. */
@Mod(Nock.MOD_ID)
public final class Nock {

    public static final String MOD_ID = "nock";
    private static final Logger LOG = LogUtils.getLogger();

    public Nock(final ModContainer container) {
        LOG.info("Nock {} loaded", container.getModInfo().getVersion());
    }
}
