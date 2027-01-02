package dev.acemagex.stint.client;

import java.util.Optional;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector2f;
import org.joml.Vector4f;

/**
 * Where words stand on the screen, in GUI pixels (0.22.0): to the right of the work, as it is seen, on the screen whole and
 * never over the crosshair, which is where the work is done.
 *
 * @param x the words' left edge
 * @param y the first row's top
 */
record WordPlace(int x, int y, int wide, int high) {

    static final int ROW = 10;
    /** From the work's edge to the words. */
    private static final int GAP = 6;
    /** From the crosshair's middle to the nearest the words may come: the crosshair is 15 wide. */
    static final int CLEAR = 12;
    /** Kept free at the screen's edge. */
    static final int EDGE = 6;
    /** A longer row is slow to read. */
    private static final int WIDEST = 200;

    /** How a frame was seen: what turns a place in the world into one on the screen, and the eye. */
    record View(Matrix4f onScreen, Vec3 eye) {

        /** The GUI pixel a place is seen at, on the screen or beside it; empty when it is not in front. */
        Optional<Vector2f> seen(final Vec3 at, final int screenWide, final int screenHigh) {
            final Vector4f v = onScreen.transform(new Vector4f((float) (at.x - eye.x), (float) (at.y - eye.y), (float) (at.z - eye.z), 1));
            if (v.w <= 0.05F) return Optional.empty();
            return Optional.of(new Vector2f((v.x / v.w + 1) / 2 * screenWide, (1 - v.y / v.w) / 2 * screenHigh));
        }
    }

    /** The place just right of the work, at the height of the eye where the work is that tall; the crosshair when the work is all around. */
    static Vector2f besideOf(final View view, final AABB work, final int screenWide, final int screenHigh) {
        return rightOf(view, work, screenWide, screenHigh).orElseGet(() -> new Vector2f(screenWide / 2F, screenHigh / 2F));
    }

    private static Optional<Vector2f> rightOf(final View view, final AABB work, final int screenWide, final int screenHigh) {
        float right = -Float.MAX_VALUE;
        for (int i = 0; i < 8; i++) {
            final Vec3 corner = new Vec3((i & 1) == 0 ? work.minX : work.maxX, (i & 2) == 0 ? work.minY : work.maxY, (i & 4) == 0 ? work.minZ : work.maxZ);
            final Optional<Vector2f> at = view.seen(corner, screenWide, screenHigh);
            // a corner beside or behind the eye: the work has no edge on the screen
            if (at.isEmpty()) return Optional.empty();
            right = Math.max(right, at.get().x);
        }
        final Vec3 middle = work.getCenter();
        final double y = Mth.clamp(view.eye().y - 0.1, work.minY + 0.1, work.maxY - 0.1);
        return Optional.of(new Vector2f(right, view.seen(new Vec3(middle.x, y, middle.z), screenWide, screenHigh).map(v -> v.y).orElse(screenHigh / 2F)));
    }

    /** Where words of this size stand on beside work the player has looked away from: on its side of the crosshair, and nowhere once its edge is off the screen (0.33.0). */
    static Optional<WordPlace> passed(final View view, final AABB work, final int screenWide, final int screenHigh, final int widest, final int rows) {
        return rightOf(view, work, screenWide, screenHigh).filter(at -> at.x >= 0 && at.x <= screenWide && at.y >= 0 && at.y <= screenHigh).map(at -> {
            final WordPlace right = of(screenWide, screenHigh, widest, rows, at);
            return at.x >= screenWide / 2F ? right : new WordPlace(Math.max(EDGE, Math.min(Math.round(at.x) + GAP, screenWide / 2 - CLEAR - widest)), right.y(), widest, right.high());
        });
    }

    /** How long a row may be before it wraps: it has to fit between the crosshair and the screen's edge. */
    static int room(final int screenWide) {
        return Math.max(40, Math.min(WIDEST, screenWide / 2 - CLEAR - EDGE));
    }

    /** Words of this size right of {@code beside}, moved in as far as the screen's edge asks. */
    static WordPlace of(final int screenWide, final int screenHigh, final int widest, final int rows, final Vector2f beside) {
        final int high = rows * ROW;
        final int x = Math.max(screenWide / 2 + CLEAR, Math.min(Math.round(beside.x) + GAP, screenWide - EDGE - widest));
        final int y = Math.max(EDGE, Math.min(Math.round(beside.y) - high / 2, screenHigh - EDGE - high));
        return new WordPlace(x, y, widest, high);
    }
}
