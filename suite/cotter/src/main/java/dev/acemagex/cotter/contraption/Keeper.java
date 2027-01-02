package dev.acemagex.cotter.contraption;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** Who keeps something for a placed block, and can take it up and lay it down again. */
public interface Keeper {

    /** Takes up what is kept for the block that stands there and forgets it there; null for nothing. */
    @Nullable
    CompoundTag lift(ServerLevel level, BlockPos pos);

    /** Keeps it for the block that stands there now; null lets go of what an earlier block may have left. */
    void lay(ServerLevel level, BlockPos pos, @Nullable CompoundTag lifted);
}
