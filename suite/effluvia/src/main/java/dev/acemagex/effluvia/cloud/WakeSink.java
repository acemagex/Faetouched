package dev.acemagex.effluvia.cloud;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

/** Told when a cloud should be looked at again: it was placed, something beside it changed, or a random tick came. */
@FunctionalInterface
public interface WakeSink {

    WakeSink NONE = (level, pos) -> { };

    void wake(ServerLevel level, BlockPos pos);
}
