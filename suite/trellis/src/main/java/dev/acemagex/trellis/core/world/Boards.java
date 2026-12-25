package dev.acemagex.trellis.core.world;

import java.util.List;
import java.util.Optional;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

/** Which board stands at a place. Each maker of boards says once how its own are found. */
public final class Boards {

    /** One maker's look-up. */
    @FunctionalInterface
    public interface Finder {
        Optional<Board> at(ServerLevel level, BlockPos pos);
    }

    /** Told of each plot a player has staked with two clicks: where a garden may now be begun. */
    @FunctionalInterface
    public interface Staked {
        void at(ServerPlayer player, BlockPos a, BlockPos b);
    }

    private static Staked staked = (player, a, b) -> {
    };

    public static void onStaked(final Staked listener) {
        staked = listener;
    }

    static void staked(final ServerPlayer player, final BlockPos a, final BlockPos b) {
        staked.at(player, a, b);
    }

    private static final List<Finder> FINDERS = new CopyOnWriteArrayList<>();

    private Boards() {
    }

    public static void finder(final Finder f) {
        FINDERS.add(f);
    }

    /** The board a position lies in, any of its three layers. Server thread. */
    public static Optional<Board> at(final ServerLevel level, final BlockPos pos) {
        for (final Finder f : FINDERS) {
            final Optional<Board> b = f.at(level, pos);
            if (b.isPresent()) return b;
        }
        return Optional.empty();
    }
}
