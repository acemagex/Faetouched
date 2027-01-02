package dev.acemagex.handandhearth.board;

import dev.acemagex.heddle.api.PatternStation;
import java.util.Collection;
import java.util.Comparator;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;

/** Which station a board serves: the nearest; of two that are equally near, the one more to the left as somebody looks at the board. */
final class Nearest {

    private Nearest() {
    }

    static boolean within(final BlockPos board, final BlockPos station) {
        final Vec3i off = station.subtract(board);
        return Math.max(Math.abs(off.getX()), Math.max(Math.abs(off.getY()), Math.abs(off.getZ()))) <= PatternStation.REACH;
    }

    static Optional<BlockPos> of(final Collection<BlockPos> stations, final BlockPos board, final Direction front) {
        // whoever looks at it looks against its front
        final Vec3i left = front.getClockWise().getNormal();
        return stations.stream().min(Comparator.<BlockPos>comparingDouble(at -> at.distSqr(board))
                .thenComparingInt(at -> -((at.getX() - board.getX()) * left.getX() + (at.getZ() - board.getZ()) * left.getZ()))
                // one above the other, or before and behind: any order, as long as it is always the same
                .thenComparing(Comparator.naturalOrder()));
    }
}
