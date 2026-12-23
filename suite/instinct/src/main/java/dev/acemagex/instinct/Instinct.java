package dev.acemagex.instinct;

import com.mojang.logging.LogUtils;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import org.slf4j.Logger;

/**
 * Instinct's entry (docs/engine.md). 0.1.0 is the mind without a game: the engine, the checker, the stories and
 * the command line live in {@code dev.acemagex.instinct.core} and {@code dev.acemagex.instinct.tool} and name no game
 * class. In the game it logs that it loaded and does nothing else.
 */
@Mod(Instinct.MOD_ID)
public final class Instinct {
    public static final String MOD_ID = "instinct";
    private static final Logger LOG = LogUtils.getLogger();

    public Instinct(final ModContainer container) {
        LOG.info("Instinct {} loaded", container.getModInfo().getVersion());
    }
}
