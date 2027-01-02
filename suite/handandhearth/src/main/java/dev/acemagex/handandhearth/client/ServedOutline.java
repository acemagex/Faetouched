package dev.acemagex.handandhearth.client;

import dev.acemagex.heddle.api.client.BlockOutline;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.OutlineHandle;
import dev.acemagex.heddle.api.client.OutlineWidth;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;

/** The outline around the station a board serves: there for a moment, one at a time. */
final class ServedOutline {

    private static final int TICKS = 30;
    private static final int COLOUR = 0xFFE8C15A;

    @Nullable
    private OutlineHandle outline;
    private int left;

    void show(final BlockPos station) {
        if (outline != null) outline.remove();
        outline = HeddleClientApi.outlines().show(new BlockOutline(station, COLOUR, OutlineWidth.MEDIUM, true));
        left = TICKS;
    }

    void tick() {
        if (outline == null || --left > 0) return;
        outline.remove();
        outline = null;
    }
}
