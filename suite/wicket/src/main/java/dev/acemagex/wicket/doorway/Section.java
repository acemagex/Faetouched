package dev.acemagex.wicket.doorway;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * Where the plane of a door runs through solid blocks on its other side. The game draws no faces between two such blocks, so a
 * door that is wider than the tunnel somebody stands in would show the caves behind the rock. Its cut faces close that.
 */
public final class Section {

    /** An edge that lies just in the plane belongs to the block behind it. */
    private static final double BEHIND = 1e-4;
    private static final double NOTHING = 1e-6;

    /**
     * What the plane cuts out of one block.
     *
     * @param left from the middle of the door, as is {@code right}; {@code low} and {@code high} from the sill
     * @param u0   where the left edge lies on a face of the block, from its left, 0 to 1; {@code u1} the right one
     * @param v0   where the upper edge lies, from above; {@code v1} the lower one
     */
    public record Face(BlockPos block, double left, double right, double low, double high, double u0, double u1, double v0, double v1) {
    }

    private Section() {
    }

    /** All of them in the opening of {@code door}, if one comes out of it at {@code to}. */
    public static List<Face> of(final Doorway door, final Doorway.Arrival to, final Predicate<BlockPos> solid) {
        final Vec3 way = Doorway.right(to.yaw()), at = to.at(), behind = Doorway.ahead(to.yaw()).scale(BEHIND);
        final double half = door.wide() / 2;
        final List<Double> edges = new ArrayList<>(List.of(-half, half));
        borders(at.x, way.x, half, edges);
        borders(at.z, way.z, half, edges);
        edges.sort(null);
        final List<Face> all = new ArrayList<>();
        for (int i = 1; i < edges.size(); i++) {
            final double left = edges.get(i - 1), right = edges.get(i);
            if (right - left < NOTHING) continue;
            final Vec3 in = at.add(way.scale((left + right) / 2)).add(behind);
            final int x = Mth.floor(in.x), z = Mth.floor(in.z);
            // the face that looks most nearly at whoever stands before the door
            final boolean byX = Math.abs(way.x) >= Math.abs(way.z);
            final double first = byX ? at.x + way.x * left - x : at.z + way.z * left - z, last = byX ? at.x + way.x * right - x : at.z + way.z * right - z;
            final boolean turned = (byX ? way.x : way.z) < 0;
            for (int y = Mth.floor(at.y); y < at.y + door.high() - NOTHING; y++) {
                final BlockPos p = new BlockPos(x, y, z);
                final double low = Math.max(y, at.y), high = Math.min(y + 1, at.y + door.high());
                if (high - low < NOTHING || !solid.test(p)) continue;
                all.add(new Face(p, left, right, low - at.y, high - at.y, share(turned ? 1 - first : first), share(turned ? 1 - last : last), share(y + 1 - high), share(y + 1 - low)));
            }
        }
        return all;
    }

    /** How far along the door it goes from one row of blocks into the next. */
    private static void borders(final double at, final double way, final double half, final List<Double> into) {
        if (Math.abs(way) < NOTHING) return;
        final double a = at - way * half, b = at + way * half;
        for (int n = Mth.ceil(Math.min(a, b)); n <= Math.max(a, b); n++) into.add(Math.clamp((n - at) / way, -half, half));
    }

    private static double share(final double d) {
        return Math.clamp(d, 0, 1);
    }
}
