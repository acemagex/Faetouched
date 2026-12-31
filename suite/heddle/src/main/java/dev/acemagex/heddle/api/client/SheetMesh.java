package dev.acemagex.heddle.api.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.Sheet;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.world.phys.Vec3;

/**
 * A bent sheet made ready to draw (suite/heddle/docs/scenes-sheets.md): its upper side, its underside and its rim, and small
 * pictures laid on it that follow its bend. Making one works every corner out; drawing it only writes them, so keep one for as
 * long as its {@link Sheet} is the same. It draws wherever its caller's pose is, in the sheet's own frame: a block entity's
 * renderer can turn it every frame. Client thread. Implemented by Heddle only.
 *
 * <p>Since 0.34.0.
 */
public final class SheetMesh {

    /** Floats to a corner: x, y, z, the way it faces, and its place in the picture, 0 to 1. */
    private static final int CORNER = 8;

    private final Sheet sheet;
    private final float[] corners;

    private SheetMesh(final Sheet sheet) {
        this.sheet = sheet;
        final int nx = sheet.across();
        final int nz = sheet.along();
        final Writer w = new Writer(2 * nx * nz + 2 * (nx + nz));
        for (int j = 0; j < nz; j++) {
            for (int i = 0; i < nx; i++) {
                for (final int[] c : new int[][] {{i, j}, {i, j + 1}, {i + 1, j + 1}, {i + 1, j}}) top(w, c[0], c[1]);
                for (final int[] c : new int[][] {{i, j}, {i + 1, j}, {i + 1, j + 1}, {i, j + 1}}) under(w, c[0], c[1]);
            }
        }
        for (int i = 0; i < nx; i++) {
            rim(w, i + 1, 0, i, 0);
            rim(w, i, nz, i + 1, nz);
        }
        for (int j = 0; j < nz; j++) {
            rim(w, 0, j, 0, j + 1);
            rim(w, nx, j + 1, nx, j);
        }
        this.corners = w.out;
    }

    public static SheetMesh of(final Sheet sheet) {
        return new SheetMesh(Objects.requireNonNull(sheet, "sheet"));
    }

    public Sheet sheet() {
        return sheet;
    }

    /** Its faces, each of four corners. */
    public int faces() {
        return corners.length / CORNER / 4;
    }

    private void top(final Writer w, final int i, final int j) {
        w.corner(sheet.point(i, j), sheet.normal(i, j), (float) i / sheet.across(), (float) j / sheet.along());
    }

    private void under(final Writer w, final int i, final int j) {
        w.corner(below(i, j), sheet.normal(i, j).reverse(), (float) i / sheet.across(), (float) j / sheet.along());
    }

    private Vec3 below(final int i, final int j) {
        return sheet.point(i, j).subtract(sheet.normal(i, j).scale(sheet.thick()));
    }

    /** The narrow face along an edge, from one point of it to the next, the sheet on the left as seen from above. */
    private void rim(final Writer w, final int i0, final int j0, final int i1, final int j1) {
        final Vec3 a = sheet.point(i0, j0);
        final Vec3 b = sheet.point(i1, j1);
        final Vec3 lower = below(i0, j0);
        Vec3 out = b.subtract(a).cross(sheet.normal(i0, j0));
        out = out.lengthSqr() < 1e-12 ? new Vec3(0, 1, 0) : out.normalize();
        final double u0 = (double) i0 / sheet.across(), v0 = (double) j0 / sheet.along(), u1 = (double) i1 / sheet.across(), v1 = (double) j1 / sheet.along();
        w.corner(a, out, inward(u0, RIM), inward(v0, RIM));
        w.corner(lower, out, inward(u0, 2 * RIM), inward(v0, 2 * RIM));
        w.corner(below(i1, j1), out, inward(u1, 2 * RIM), inward(v1, 2 * RIM));
        w.corner(b, out, inward(u1, RIM), inward(v1, RIM));
    }

    /** The rim shows a narrow strip just inside the picture's edge: on the edge itself the atlas already gives the picture beside it. */
    private static final double RIM = 0.03;

    private static float inward(final double at, final double by) {
        return (float) (0.5 + (at - 0.5) * (1 - 2 * by));
    }

    /**
     * The sheet with one picture over its whole length and breadth.
     *
     * @param out  a buffer of an entity's vertex form (such as {@code RenderType.entityCutout} of the picture's atlas)
     * @param argb the colour laid over it
     */
    public void draw(final PoseStack.Pose pose, final VertexConsumer out, final TextureAtlasSprite picture, final int argb, final int light) {
        write(corners, pose, out, picture, argb, light);
    }

    /** A picture laid on the sheet; keep it as long as the mesh. */
    public final class Patch {
        private final float[] at;

        private Patch(final float[] at) {
            this.at = at;
        }

        /** Draws it; {@code out} is a buffer that lets what is clear in the picture show through (such as {@code RenderType.entityTranslucent}). */
        public void draw(final PoseStack.Pose pose, final VertexConsumer out, final TextureAtlasSprite picture, final int argb, final int light) {
            write(at, pose, out, picture, argb, light);
        }
    }

    /**
     * A square picture laid on the upper side, bent as the sheet is.
     *
     * @param x      its middle in the sheet's ground plan
     * @param radius half its side, in blocks of the plan; what would hang over the edge is left out
     * @param turn   how far it is turned in the plan, in radians, from x toward z
     * @param lift   how far above the sheet it lies, so that the two don't flicker
     */
    public Patch patch(final double x, final double z, final double radius, final double turn, final double lift) {
        final double cos = Math.cos(turn) * radius, sin = Math.sin(turn) * radius;
        return patch(x, z, new Vec3(cos, 0, sin), new Vec3(-sin, 0, cos), lift);
    }

    /**
     * The same, longer one way than the other.
     *
     * @param right from its middle to the middle of the picture's right side; only {@code x} and {@code z} are read
     * @param down  from its middle to the middle of its lower side
     */
    public Patch patch(final double x, final double z, final Vec3 right, final Vec3 down, final double lift) {
        final int n = 6;
        final Vec3[] points = new Vec3[(n + 1) * (n + 1)];
        final Vec3[] ways = new Vec3[points.length];
        for (int k = 0; k < points.length; k++) {
            final double u = 2.0 * (k % (n + 1)) / n - 1, v = 2.0 * (k / (n + 1)) / n - 1;
            final Optional<Sheet.Spot> s = sheet.at(x + u * right.x + v * down.x, z + u * right.z + v * down.z);
            if (s.isEmpty()) continue;
            points[k] = s.get().point().add(s.get().normal().scale(lift));
            ways[k] = s.get().normal();
        }
        final Writer w = new Writer(n * n);
        int faces = 0;
        for (int j = 0; j < n; j++) {
            for (int i = 0; i < n; i++) {
                final int[] c = {j * (n + 1) + i, (j + 1) * (n + 1) + i, (j + 1) * (n + 1) + i + 1, j * (n + 1) + i + 1};
                if (points[c[0]] == null || points[c[1]] == null || points[c[2]] == null || points[c[3]] == null) continue;
                for (final int k : c) w.corner(points[k], ways[k], (float) (k % (n + 1)) / n, (float) (k / (n + 1)) / n);
                faces++;
            }
        }
        return new Patch(java.util.Arrays.copyOf(w.out, faces * 4 * CORNER));
    }

    private static void write(final float[] c, final PoseStack.Pose pose, final VertexConsumer out, final TextureAtlasSprite picture, final int argb, final int light) {
        for (int i = 0; i < c.length; i += CORNER) {
            out.addVertex(pose, c[i], c[i + 1], c[i + 2]).setColor(argb).setUv(picture.getU(c[i + 6]), picture.getV(c[i + 7]))
                    .setOverlay(OverlayTexture.NO_OVERLAY).setLight(light).setNormal(pose, c[i + 3], c[i + 4], c[i + 5]);
        }
    }

    private static final class Writer {
        private final float[] out;
        private int n;

        private Writer(final int faces) {
            out = new float[faces * 4 * CORNER];
        }

        private void corner(final Vec3 p, final Vec3 way, final float u, final float v) {
            for (final double d : new double[] {p.x, p.y, p.z, way.x, way.y, way.z, u, v}) out[n++] = (float) d;
        }
    }
}
