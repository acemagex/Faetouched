package dev.acemagex.effluvia.compat.kubejs;

import dev.acemagex.effluvia.api.EffluviaApi;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** The global {@code Effluvia} in server scripts: {@link EffluviaApi} as one object, with nothing but numbers and strings. */
public final class EffluviaScript {

    EffluviaScript() {
    }

    public String gasAt(final ServerLevel level, final BlockPos pos) {
        return EffluviaApi.gasAt(level, pos);
    }

    public int layersAt(final ServerLevel level, final BlockPos pos) {
        return EffluviaApi.layersAt(level, pos);
    }

    public String cellAt(final ServerLevel level, final BlockPos pos) {
        return EffluviaApi.cellAt(level, pos).kind().name().toLowerCase(Locale.ROOT);
    }

    public int roomAt(final ServerLevel level, final BlockPos pos, final String gas) {
        return EffluviaApi.roomAt(level, pos, gas);
    }

    public int add(final ServerLevel level, final BlockPos pos, final String gas, final int layers) {
        return EffluviaApi.add(level, pos, gas, layers);
    }

    public int take(final ServerLevel level, final BlockPos pos, final int layers) {
        return EffluviaApi.take(level, pos, layers);
    }

    public int move(final ServerLevel level, final BlockPos from, final BlockPos to, final int layers) {
        return EffluviaApi.move(level, from, to, layers);
    }

    public void hold(final ServerLevel level, final BlockPos pos, final int ticks) {
        EffluviaApi.hold(level, pos, ticks);
    }

    public void release(final ServerLevel level, final BlockPos pos) {
        EffluviaApi.release(level, pos);
    }

    public String gasOf(final String fluid) {
        return EffluviaApi.gasOf(fluid);
    }

    public boolean rises(final String gas) {
        return EffluviaApi.rises(gas);
    }
}
