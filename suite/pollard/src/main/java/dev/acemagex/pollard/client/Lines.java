package dev.acemagex.pollard.client;

import com.dtteam.dynamictrees.tree.TreeHelper;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.pollard.client.lean.Leaning;
import dev.acemagex.pollard.rules.Bark;
import dev.acemagex.pollard.rules.TreeRules;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Lines on a trunk's bark and on the ground before it, as Heddle draws them. */
final class Lines {

    private static final Vec3 UP = new Vec3(0, 1, 0);
    /** The ground is looked for this far above and below where it was a block nearer to the tree. */
    private static final int STEP = 4;

    private Lines() {
    }

    static Drawing ribbon(final String key, final Level level, final List<Vec3> points, final Vec3 normal, final double width, final int argb, final Layer layer, final Blend blend) {
        return new Drawing.Ribbon(key, points.stream().map(p -> new RibbonPoint(new Anchor.Point(level.dimension(), p, Optional.of(normal)))).toList(), (float) width, argb, List.of(), layer, blend);
    }

    /** A line across one side of the bark, level, from one place to another right of its middle, where the bark of a leaning tree is seen. */
    static Drawing across(final String key, final Level level, final Bark bark, final Direction side, final double from, final double to, final double up, final double width, final int argb, final Layer layer, final Blend blend) {
        final Vec3 lean = Leaning.INSTANCE.bark(bark, up);
        return ribbon(key, level, List.of(bark.at(side, from, up, 0).add(lean), bark.at(side, to, up, 0).add(lean)), Vec3.atLowerCornerOf(side.getNormal()), width, argb, layer, blend);
    }

    // ---- the ground ------------------------------------------------------------------------------------------------

    /** How tall a tree is, crown and all, in blocks. */
    static int tall(final Level level, final BlockPos base) {
        int high = 1;
        while (high < TreeRules.TALLEST && TreeHelper.isTreePart(level.getBlockState(base.above(high)))) high++;
        return high;
    }

    /** The ground a tree this tall would lie on if it fell this way, a point to each block; it ends at a wall or an edge. */
    static List<Vec3> ground(final Level level, final Bark bark, final Direction way, final int tall) {
        final List<Vec3> out = new ArrayList<>();
        final Vec3 foot = bark.at(way, 0, 0, 0);
        out.add(foot);
        final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int y = bark.base().getY();
        for (int far = 1; far <= tall; far++) {
            final double x = foot.x + way.getStepX() * far;
            final double z = foot.z + way.getStepZ() * far;
            final Optional<Double> top = top(level, at.set(BlockPos.containing(x, y, z)));
            if (top.isEmpty()) break;
            y = (int) Math.floor(top.get() + 1e-6);
            out.add(new Vec3(x, top.get(), z));
        }
        return out;
    }

    /** The top of the ground nearest to a height, a tree's own parts looked through; none where there is no such ground. */
    private static Optional<Double> top(final Level level, final BlockPos.MutableBlockPos at) {
        final int y = at.getY();
        // up out of the ground, else down to it
        for (int up = 0; up <= STEP; up++) {
            if (solid(level, at.setY(y + up)) > 0) continue;
            for (int down = up - 1; down >= -STEP; down--) {
                final double high = solid(level, at.setY(y + down));
                if (high > 0) return Optional.of(y + down + high);
            }
            return Optional.empty();
        }
        return Optional.empty();
    }

    private static double solid(final Level level, final BlockPos at) {
        final BlockState state = level.getBlockState(at);
        return state.isAir() || TreeHelper.isTreePart(state) ? 0 : Math.max(0, state.getCollisionShape(level, at).max(Direction.Axis.Y));
    }

    static Drawing onGround(final String key, final Level level, final List<Vec3> points, final double width, final int argb) {
        return ribbon(key, level, points, UP, width, argb, Layer.DECAL, Blend.TINT);
    }
}
