package dev.acemagex.cotter.compat.qualia;

import dev.acemagex.cotter.contraption.Keeper;
import dev.acemagex.qualia.api.QualiaApi;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import org.jetbrains.annotations.Nullable;

/** Qualia keeps the values of placed blocks. Loaded only with Qualia. */
public final class QualiaKeeper implements Keeper {

    @Override
    @Nullable
    public CompoundTag lift(final ServerLevel level, final BlockPos pos) {
        return QualiaApi.liftPlaced(level, pos);
    }

    @Override
    public void lay(final ServerLevel level, final BlockPos pos, @Nullable final CompoundTag lifted) {
        QualiaApi.layPlaced(level, pos, lifted);
    }
}
