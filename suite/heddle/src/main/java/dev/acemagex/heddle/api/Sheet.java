package dev.acemagex.heddle.api;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import it.unimi.dsi.fastutil.floats.FloatArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.Direction;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.VarInt;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A thin bent sheet: a grid of points in a frame of its own, x across it, z along it, y up out of its upper side, in blocks
 * (suite/heddle/docs/scenes-sheets.md). What bends it is its maker's: Heddle draws one ({@code api.client.SheetMesh}) and picks one
 * ({@link PickShape.Surface}). A value: a sheet that bends further is a new sheet. Implemented by Heddle only.
 *
 * <p>Stored {@code { "across": 16, "along": 16, "points": [x, y, z, ...], "thick"?: 0.02 }}, its points row by row, each row across.
 *
 * <p>Since 0.34.0.
 */
public final class Sheet {

    /** Squares at most, each way. */
    public static final int MAX = 32;

    private final int across;
    private final int along;
    private final double thick;
    private final float[] points;
    private final float[] normals;
    private final AABB bounds;

    /** What a sheet's maker gives for each point of its grid, by its place in it. */
    @FunctionalInterface
    public interface Shape {
        /** The point at {@code u} across and {@code v} along, each 0 to 1. */
        Vec3 at(double u, double v);
    }

    private Sheet(final int across, final int along, final double thick, final float[] points) {
        if (across < 1 || across > MAX || along < 1 || along > MAX) throw new IllegalArgumentException("a sheet has 1 to " + MAX + " squares each way, not " + across + " by " + along);
        if (points.length != (across + 1) * (along + 1) * 3) throw new IllegalArgumentException("a sheet of " + across + " by " + along + " squares has " + (across + 1) * (along + 1) + " points");
        if (!(thick >= 0 && thick <= 1)) throw new IllegalArgumentException("a sheet is 0 to 1 blocks thick, not " + thick);
        double minX = 64, minY = 64, minZ = 64, maxX = -64, maxY = -64, maxZ = -64;
        for (int i = 0; i < points.length; i += 3) {
            for (int a = 0; a < 3; a++) if (!(Math.abs(points[i + a]) <= 64)) throw new IllegalArgumentException("a sheet's points lie within 64 blocks of its frame, not at " + points[i + a]);
            minX = Math.min(minX, points[i]);
            maxX = Math.max(maxX, points[i]);
            minY = Math.min(minY, points[i + 1]);
            maxY = Math.max(maxY, points[i + 1]);
            minZ = Math.min(minZ, points[i + 2]);
            maxZ = Math.max(maxZ, points[i + 2]);
        }
        this.across = across;
        this.along = along;
        this.thick = thick;
        this.points = points;
        this.bounds = new AABB(minX, minY, minZ, maxX, maxY, maxZ);
        this.normals = normals(across, along, points);
    }

    public static Sheet of(final int across, final int along, final double thick, final Shape shape) {
        if (across < 1 || across > MAX || along < 1 || along > MAX) throw new IllegalArgumentException("a sheet has 1 to " + MAX + " squares each way, not " + across + " by " + along);
        final float[] out = new float[(across + 1) * (along + 1) * 3];
        int n = 0;
        for (int j = 0; j <= along; j++) {
            for (int i = 0; i <= across; i++) {
                final Vec3 p = shape.at((double) i / across, (double) j / along);
                out[n++] = (float) p.x;
                out[n++] = (float) p.y;
                out[n++] = (float) p.z;
            }
        }
        return new Sheet(across, along, thick, out);
    }

    /** Each point's own direction: that of the four squares about it together, so light runs over the sheet without edges. */
    private static float[] normals(final int across, final int along, final float[] p) {
        final float[] out = new float[p.length];
        for (int j = 0; j <= along; j++) {
            for (int i = 0; i <= across; i++) {
                double x = 0, y = 0, z = 0;
                // a square's two diagonals: at the corner of a sheet bent round its edges run in one line and tell nothing
                for (int m = Math.max(0, j - 1); m <= Math.min(along - 1, j); m++) {
                    for (int k = Math.max(0, i - 1); k <= Math.min(across - 1, i); k++) {
                        final int nw = 3 * (m * (across + 1) + k), ne = nw + 3, sw = nw + 3 * (across + 1), se = sw + 3;
                        final double ax = p[se] - p[nw], ay = p[se + 1] - p[nw + 1], az = p[se + 2] - p[nw + 2];
                        final double bx = p[ne] - p[sw], by = p[ne + 1] - p[sw + 1], bz = p[ne + 2] - p[sw + 2];
                        x += ay * bz - az * by;
                        y += az * bx - ax * bz;
                        z += ax * by - ay * bx;
                    }
                }
                final double len = Math.sqrt(x * x + y * y + z * z);
                final int at = 3 * (j * (across + 1) + i);
                // two rows on one spot have no direction: up, as the flat sheet's
                out[at] = len < 1e-9 ? 0 : (float) (x / len);
                out[at + 1] = len < 1e-9 ? 1 : (float) (y / len);
                out[at + 2] = len < 1e-9 ? 0 : (float) (z / len);
            }
        }
        return out;
    }

    /** The sheet a share of the way to another of the same squares: 0 is this one, 1 the other. For a bend that is seen to happen. */
    public Sheet toward(final Sheet other, final double share) {
        if (other.across != across || other.along != along) throw new IllegalArgumentException("only a sheet of as many squares can be bent into another");
        final float[] out = new float[points.length];
        for (int i = 0; i < out.length; i++) out[i] = (float) (points[i] + (other.points[i] - points[i]) * share);
        return new Sheet(across, along, thick, out);
    }

    public int across() {
        return across;
    }

    public int along() {
        return along;
    }

    public double thick() {
        return thick;
    }

    /** The box about its upper side. */
    public AABB bounds() {
        return bounds;
    }

    /** A point of the grid: {@code i} from 0 to across, {@code j} from 0 to along. */
    public Vec3 point(final int i, final int j) {
        return read(points, i, j);
    }

    /** The way the upper side faces there, of length 1. */
    public Vec3 normal(final int i, final int j) {
        return read(normals, i, j);
    }

    private Vec3 read(final float[] from, final int i, final int j) {
        if (i < 0 || i > across || j < 0 || j > along) throw new IndexOutOfBoundsException("no point " + i + ", " + j + " in a sheet of " + across + " by " + along);
        final int n = 3 * (j * (across + 1) + i);
        return new Vec3(from[n], from[n + 1], from[n + 2]);
    }

    /** A place on the sheet and the way it faces there. */
    public record Spot(Vec3 point, Vec3 normal) { }

    /** The place on the sheet over or under a point of the ground plan; the highest where it folds over itself, empty beside it. */
    public Optional<Spot> at(final double x, final double z) {
        if (x < bounds.minX - EDGE || x > bounds.maxX + EDGE || z < bounds.minZ - EDGE || z > bounds.maxZ + EDGE) return Optional.empty();
        Spot best = null;
        for (int t = 0; t < across * along * 2; t++) {
            final int[] c = corners(t);
            final double x0 = points[c[0]], z0 = points[c[0] + 2];
            final double ax = points[c[1]] - x0, az = points[c[1] + 2] - z0, bx = points[c[2]] - x0, bz = points[c[2] + 2] - z0;
            final double det = ax * bz - bx * az;
            if (Math.abs(det) < 1e-12) continue;
            final double u = ((x - x0) * bz - bx * (z - z0)) / det, v = (ax * (z - z0) - (x - x0) * az) / det;
            if (u < -EDGE || v < -EDGE || u + v > 1 + EDGE) continue;
            final Vec3 p = mix(points, c, u, v);
            if (best == null || p.y > best.point().y) best = new Spot(p, mix(normals, c, u, v).normalize());
        }
        return Optional.ofNullable(best);
    }

    /** A point this near an edge is on it: two squares that share it both have it, and rounding leaves no gap. */
    private static final double EDGE = 1e-6;

    /** The nearest place a segment meets the sheet, from either side; its part is the square's place in the grid. */
    Optional<ShapeHit> clip(final Vec3 from, final Vec3 to) {
        final AABB box = bounds.inflate(1e-3);
        if (!box.contains(from) && box.clip(from, to).isEmpty()) return Optional.empty();
        final double dx = to.x - from.x, dy = to.y - from.y, dz = to.z - from.z;
        double best = Double.MAX_VALUE;
        int part = -1;
        double nx = 0, ny = 0, nz = 0;
        for (int t = 0; t < across * along * 2; t++) {
            final int[] c = corners(t);
            final double ax = points[c[1]] - points[c[0]], ay = points[c[1] + 1] - points[c[0] + 1], az = points[c[1] + 2] - points[c[0] + 2];
            final double bx = points[c[2]] - points[c[0]], by = points[c[2] + 1] - points[c[0] + 1], bz = points[c[2] + 2] - points[c[0] + 2];
            // Moeller and Trumbore's test
            final double px = dy * bz - dz * by, py = dz * bx - dx * bz, pz = dx * by - dy * bx;
            final double det = ax * px + ay * py + az * pz;
            if (Math.abs(det) < 1e-14) continue;
            final double sx = from.x - points[c[0]], sy = from.y - points[c[0] + 1], sz = from.z - points[c[0] + 2];
            final double u = (sx * px + sy * py + sz * pz) / det;
            if (u < -EDGE || u > 1 + EDGE) continue;
            final double qx = sy * az - sz * ay, qy = sz * ax - sx * az, qz = sx * ay - sy * ax;
            final double v = (dx * qx + dy * qy + dz * qz) / det;
            if (v < -EDGE || u + v > 1 + EDGE) continue;
            final double s = (bx * qx + by * qy + bz * qz) / det;
            if (s < 0 || s > 1 || s >= best) continue;
            best = s;
            part = t / 2;
            nx = ay * bz - az * by;
            ny = az * bx - ax * bz;
            nz = ax * by - ay * bx;
        }
        if (part < 0) return Optional.empty();
        final boolean behind = nx * dx + ny * dy + nz * dz > 0;
        final Direction face = Direction.getNearest(behind ? -nx : nx, behind ? -ny : ny, behind ? -nz : nz);
        return Optional.of(new ShapeHit(new Vec3(from.x + dx * best, from.y + dy * best, from.z + dz * best), face, part, best));
    }

    /** Where the three corners of a triangle begin in the points: two to a square, wound so that the upper side is its front. */
    private int[] corners(final int triangle) {
        final int square = triangle / 2;
        final int nw = 3 * (square / across * (across + 1) + square % across);
        final int sw = nw + 3 * (across + 1);
        return triangle % 2 == 0 ? new int[] {nw, sw, sw + 3} : new int[] {nw, sw + 3, nw + 3};
    }

    private static Vec3 mix(final float[] of, final int[] c, final double u, final double v) {
        final double w = 1 - u - v;
        return new Vec3(of[c[0]] * w + of[c[1]] * u + of[c[2]] * v, of[c[0] + 1] * w + of[c[1] + 1] * u + of[c[2] + 1] * v,
                of[c[0] + 2] * w + of[c[1] + 2] * u + of[c[2] + 2] * v);
    }

    @Override
    public boolean equals(final Object o) {
        return this == o || o instanceof Sheet s && s.across == across && s.along == along && s.thick == thick && Arrays.equals(s.points, points);
    }

    @Override
    public int hashCode() {
        return 31 * Arrays.hashCode(points) + across;
    }

    private static final Codec<List<Float>> POINTS = Codec.FLOAT.listOf(12, (MAX + 1) * (MAX + 1) * 3);

    /** The stored form; a grid whose points don't fit its size is refused. */
    public static final Codec<Sheet> CODEC = FormCodecs.refusing(RecordCodecBuilder.create(i -> i.group(
            Codec.intRange(1, MAX).fieldOf("across").forGetter(Sheet::across),
            Codec.intRange(1, MAX).fieldOf("along").forGetter(Sheet::along),
            POINTS.fieldOf("points").forGetter(s -> FloatArrayList.wrap(s.points)),
            Codec.DOUBLE.optionalFieldOf("thick", 0.02).forGetter(Sheet::thick)
    ).apply(i, (across, along, points, thick) -> new Sheet(across, along, thick, new FloatArrayList(points).toFloatArray()))));

    /** The sent form: its squares each way, its thickness, its points as floats. */
    public static final StreamCodec<ByteBuf, Sheet> STREAM_CODEC = StreamCodec.of((b, s) -> {
        VarInt.write(b, s.across);
        VarInt.write(b, s.along);
        b.writeDouble(s.thick);
        for (final float f : s.points) b.writeFloat(f);
    }, b -> {
        final int across = VarInt.read(b);
        final int along = VarInt.read(b);
        if (across < 1 || across > MAX || along < 1 || along > MAX) throw new IllegalArgumentException("a sheet has 1 to " + MAX + " squares each way, not " + across + " by " + along);
        final double thick = b.readDouble();
        final float[] points = new float[(across + 1) * (along + 1) * 3];
        for (int i = 0; i < points.length; i++) points[i] = b.readFloat();
        return new Sheet(across, along, thick, points);
    });
}
