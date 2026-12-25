package dev.acemagex.effluvia.compat.kubejs;

import dev.acemagex.effluvia.api.EffluviaApi;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The global {@code Effluvia} in server scripts: of {@link EffluviaApi}, what a script needs. A machine's calls are for Java. */
public final class EffluviaScript {

    EffluviaScript() {
    }

    public String gasAt(final ServerLevel level, final BlockPos pos) {
        return EffluviaApi.gasAt(level, pos);
    }

    public int layersAt(final ServerLevel level, final BlockPos pos) {
        return EffluviaApi.layersAt(level, pos);
    }

    public int add(final ServerLevel level, final BlockPos pos, final String gas, final int layers) {
        return EffluviaApi.add(level, pos, gas, layers);
    }

    public int take(final ServerLevel level, final BlockPos pos, final int layers) {
        return EffluviaApi.take(level, pos, layers);
    }
}
