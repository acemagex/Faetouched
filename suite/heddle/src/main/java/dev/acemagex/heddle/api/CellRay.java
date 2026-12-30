package dev.acemagex.heddle.api;

import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec3;

/**
 * The cell pick's ray (0.13.0, suite/heddle/docs/scenes-picking-and-effects.md; the second drawing trial's {@code CellRay}): a segment
 * stepped cell to cell through a mask (Amanatides and Woo's walk), in the shape's frame, where one cell is
 * {@code 1 / resolution} of a unit and the grid's corner is the origin. Package-private: {@link PickShape.Cells} is its one
 * caller, so the api names no class outside it.
 */
final class CellRay {

    private CellRay() {
    }

    /** The first solid cell along the segment, as a hit in the shape's frame (point in its units, the face entered, the cell's index), or none. */
    static Optional<ShapeHit> cast(final CellMask g, final Vec3 fromUnits, final Vec3 toUnits) {
        final int res = g.resolution();
        final double ox = fromUnits.x * res;
        final double oy = fromUnits.y * res;
        final double oz = fromUnits.z * res;
        final double dx = toUnits.x * res - ox;
        final double dy = toUnits.y * res - oy;
        final double dz = toUnits.z * res - oz;
        // clip the segment to the grid's box
        final double[] hi = {g.nx(), g.ny(), g.nz()};
        final double[] o = {ox, oy, oz};
        final double[] d = {dx, dy, dz};
        double tIn = 0;
        double tOut = 1;
        int inAxis = -1;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(d[i]) < 1e-12) {
                if (o[i] < 0 || o[i] > hi[i]) return Optional.empty();
                continue;
            }
            double t0 = (0 - o[i]) / d[i];
            double t1 = (hi[i] - o[i]) / d[i];
            if (t0 > t1) {
                final double s = t0;
                t0 = t1;
                t1 = s;
            }
            if (t0 > tIn) {
                tIn = t0;
                inAxis = i;
            }
            tOut = Math.min(tOut, t1);
            if (tIn > tOut) return Optional.empty();
        }
        final double eps = 1e-9;
        int cx = clamp((int) Math.floor(ox + dx * tIn + Math.signum(dx) * eps), g.nx());
        int cy = clamp((int) Math.floor(oy + dy * tIn + Math.signum(dy) * eps), g.ny());
        int cz = clamp((int) Math.floor(oz + dz * tIn + Math.signum(dz) * eps), g.nz());
        Direction face = inAxis < 0 ? null : entryFace(inAxis, d[inAxis]);
        final int stepX = dx > 0 ? 1 : -1;
        final int stepY = dy > 0 ? 1 : -1;
        final int stepZ = dz > 0 ? 1 : -1;
        final double tdx = Math.abs(dx) < 1e-12 ? Double.MAX_VALUE : Math.abs(1 / dx);
        final double tdy = Math.abs(dy) < 1e-12 ? Double.MAX_VALUE : Math.abs(1 / dy);
        final double tdz = Math.abs(dz) < 1e-12 ? Double.MAX_VALUE : Math.abs(1 / dz);
        double tmx = Math.abs(dx) < 1e-12 ? Double.MAX_VALUE : ((dx > 0 ? cx + 1 : cx) - ox) / dx;
        double tmy = Math.abs(dy) < 1e-12 ? Double.MAX_VALUE : ((dy > 0 ? cy + 1 : cy) - oy) / dy;
        double tmz = Math.abs(dz) < 1e-12 ? Double.MAX_VALUE : ((dz > 0 ? cz + 1 : cz) - oz) / dz;
        double t = tIn;
        while (t <= tOut && cx >= 0 && cy >= 0 && cz >= 0 && cx < g.nx() && cy < g.ny() && cz < g.nz()) {
            if (g.has(cx, cy, cz)) {
                if (face == null) {
                    // started inside the box: name the face behind the strongest heading, as a box's clip does
                    final int a = Math.abs(dx) >= Math.abs(dy) && Math.abs(dx) >= Math.abs(dz) ? 0 : Math.abs(dy) >= Math.abs(dz) ? 1 : 2;
                    face = entryFace(a, d[a]);
                }
                final Vec3 point = new Vec3((ox + dx * t) / res, (oy + dy * t) / res, (oz + dz * t) / res);
                return Optional.of(new ShapeHit(point, face, (cy * g.nz() + cz) * g.nx() + cx, t));
            }
            if (tmx <= tmy && tmx <= tmz) {
                t = tmx;
                tmx += tdx;
                cx += stepX;
                face = entryFace(0, dx);
            } else if (tmy <= tmz) {
                t = tmy;
                tmy += tdy;
                cy += stepY;
                face = entryFace(1, dy);
            } else {
                t = tmz;
                tmz += tdz;
                cz += stepZ;
                face = entryFace(2, dz);
            }
        }
        return Optional.empty();
    }

    /** The face a ray moving along an axis enters a cell by: moving toward +x it enters by the -x face (west). */
    static Direction entryFace(final int axis, final double delta) {
        return switch (axis) {
            case 0 -> delta > 0 ? Direction.WEST : Direction.EAST;
            case 1 -> delta > 0 ? Direction.DOWN : Direction.UP;
            default -> delta > 0 ? Direction.NORTH : Direction.SOUTH;
        };
    }

    private static int clamp(final int c, final int n) {
        return Math.max(0, Math.min(n - 1, c));
    }
}
