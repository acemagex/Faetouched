package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import javax.imageio.ImageIO;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/**
 * 0.20.0 (B-223, the author on the vein's chiselled line: "The darkening could also use some noise, so it's not all the
 * same darkness. Say, a 30% variance in brightness with where it currently is being the center of that 30%."): the band
 * the pattern fills, and that a place in the world always has the same pixel. The draw itself needs a running client.
 */
class GrainTest {

    private static final int SIZE = Grain.BLOCKS * 16;

    private static int[] picture() throws Exception {
        try (InputStream in = GrainTest.class.getResourceAsStream("/assets/heddle/textures/drawing/grain.png")) {
            final BufferedImage image = ImageIO.read(in);
            assertEquals(SIZE, image.getWidth());
            assertEquals(SIZE, image.getHeight());
            return image.getRGB(0, 0, SIZE, SIZE, null, 0, SIZE);
        }
    }

    /** What the crack blend leaves of a surface's light: twice the source. */
    private static double left(final int pixel) {
        return 2 * (pixel & 0xFF) / 255.0;
    }

    @Test
    void theCutRockKeepsFrom45To75PercentOfItsLight() throws Exception {
        double low = 1;
        double high = 0;
        double sum = 0;
        final int[] px = Grain.pixels(picture(), 0x66000000, 0.3F, true);
        for (final int p : px) {
            assertEquals(0xFF, p >>> 24, "opaque, or the crack shader drops it");
            low = Math.min(low, left(p));
            high = Math.max(high, left(p));
            sum += left(p);
        }
        assertEquals(0.45, low, 0.006);
        assertEquals(0.75, high, 0.006);
        assertEquals(0.6, sum / px.length, 0.006, "where it was is the middle");
        // evenly filled: a sixth of the rock in each twentieth of the band
        for (double from = 0.45; from < 0.74; from += 0.05) {
            final double at = from;
            final long n = java.util.Arrays.stream(px).filter(p -> left(p) >= at && left(p) < at + 0.05).count();
            assertEquals(1 / 6.0, (double) n / px.length, 0.04, "from " + at);
        }
    }

    @Test
    void laidOverItIsUnevenByTheSame() throws Exception {
        final int[] greys = picture();
        final int[] dark = Grain.pixels(greys, 0x66000000, 0.3F, true);
        final int[] tint = Grain.pixels(greys, 0x66000000, 0.3F, false);
        for (int i = 0; i < greys.length; i++) assertEquals(left(dark[i]), 1 - (tint[i] >>> 24) / 255.0, 0.01);
    }

    @Test
    void theBandStopsAtBlackAndAtTheRocksOwnLight() {
        assertEquals(1, Grain.strength(0.9F, 0.4F, 0), 1e-6);
        assertEquals(0, Grain.strength(0.1F, 0.4F, 255), 1e-6);
        assertEquals(Darkening.NEUTRAL, Grain.pixels(new int[] {0xFFFFFFFF}, 0x1A000000, 0.4F, true)[0]);
        // a colour keeps its own channels at every strength
        for (final int p : Grain.pixels(new int[] {0, 0x80, 0xFF}, 0x66FF0000, 0.3F, true)) assertEquals(0x7F, p >> 16 & 0xFF);
    }

    @Test
    void theMeanHoldsFromAfar() throws Exception {
        int[] px = Grain.pixels(picture(), 0x66000000, 0.3F, true);
        for (int s = SIZE; s > 1; s /= 2) px = Grain.half(px, s);
        assertEquals(1, px.length);
        assertEquals(0.6, left(px[0]), 0.02);
        assertEquals(0xFF, px[0] >>> 24);
    }

    private static List<RibbonGeometry.Quad> strip(final Vec3 from, final Vec3 to, final Vec3 normal, final double lift) {
        return RibbonGeometry.quads(List.of(new RibbonGeometry.Point(from, normal), new RibbonGeometry.Point(to, normal)), 0.12, lift);
    }

    /** The pixel of the pattern a place on a quad shows, from its coordinates at the corners: 0 at a, t along to b, s across to d. */
    private static int pixel(final RibbonGeometry.Quad q, final double t, final double s) {
        final float[] uv = Grain.uv(q);
        final double u = uv[0] + (uv[2] - uv[0]) * t + (uv[6] - uv[0]) * s;
        final double v = uv[1] + (uv[3] - uv[1]) * t + (uv[7] - uv[1]) * s;
        return (int) Math.floorMod((long) Math.floor(v * SIZE), (long) SIZE) * SIZE + (int) Math.floorMod((long) Math.floor(u * SIZE), (long) SIZE);
    }

    private static void sameAlong(final Vec3 from, final Vec3 dir, final Vec3 normal) {
        final double length = 5;
        final RibbonGeometry.Quad whole = strip(from, from.add(dir.scale(length)), normal, 0.006).get(0);
        // drawn again in pieces, from other ends and the other way round
        final RibbonGeometry.Quad back = strip(from.add(dir.scale(length)), from, normal, 0.006).get(0);
        for (double at = 0.013; at < length - 0.6; at += 0.0371) {
            final RibbonGeometry.Quad piece = RibbonGeometry.stretch(List.of(whole), at - 0.013, at + 0.5).get(0);
            final int seen = pixel(whole, at / length, 0.3);
            assertEquals(seen, pixel(piece, 0.013 / 0.513, 0.3), "at " + at);
            assertEquals(seen, pixel(back, 1 - at / length, 0.7), "at " + at);
        }
    }

    @Test
    void aPlaceHasOnePixelHoweverItIsDrawn() {
        final Vec3 x = new Vec3(1, 0, 0);
        final Vec3 y = new Vec3(0, 1, 0);
        final Vec3 z = new Vec3(0, 0, 1);
        for (final double far : new double[] {0, -3, 29_000_000}) {
            final Vec3 o = new Vec3(far + 0.3217, 64.2719, 7 - far + 0.1113);
            sameAlong(new Vec3(o.x, 65, o.z), x, y);
            sameAlong(new Vec3(o.x, 65, o.z), z, y.scale(-1));
            sameAlong(new Vec3(Math.floor(o.x), o.y, o.z), y, x);
            sameAlong(new Vec3(o.x, o.y, Math.floor(o.z)), x, z.scale(-1));
        }
    }

    @Test
    void aPixelIsAPixelOfTheBlock() {
        // a strip along x on a floor: the coordinates change by one 64th of the pattern for a 16th of a block, from a block's edge
        final RibbonGeometry.Quad q = strip(new Vec3(8, 65, 0.5), new Vec3(9, 65, 0.5), new Vec3(0, 1, 0), 0.006).get(0);
        final float[] uv = Grain.uv(q);
        assertEquals(16.0 / SIZE, Math.abs(uv[2] - uv[0]), 1e-6);
        assertEquals(0, uv[0] * SIZE - Math.rint(uv[0] * SIZE), 1e-4, "its pixels begin where the block's do");
        // and the pattern differs from one plane to the next
        assertFalse(java.util.Arrays.equals(uv, Grain.uv(strip(new Vec3(8, 66, 0.5), new Vec3(9, 66, 0.5), new Vec3(0, 1, 0), 0.006).get(0))));
        // but not with how far a layer lifts the strip
        assertArrayEquals(uv, Grain.uv(strip(new Vec3(8, 65, 0.5), new Vec3(9, 65, 0.5), new Vec3(0, 1, 0), 0.012).get(0)), 1e-6F);
    }

    @Test
    void thePatternTilesSoftly() throws Exception {
        final int[] px = picture();
        // neighbours are alike, across the picture's edge as inside it: patches, not salt and pepper
        final List<Double> inside = new ArrayList<>();
        final List<Double> over = new ArrayList<>();
        for (int y = 0; y < SIZE; y++) {
            for (int x = 0; x < SIZE; x++) {
                final double step = Math.abs((px[y * SIZE + x] & 0xFF) - (px[y * SIZE + (x + 1) % SIZE] & 0xFF));
                (x == SIZE - 1 ? over : inside).add(step);
            }
        }
        final double a = inside.stream().mapToDouble(d -> d).average().orElseThrow();
        final double b = over.stream().mapToDouble(d -> d).average().orElseThrow();
        assertTrue(a > 8 && a < 50, "a step of " + a + " greys on average");
        assertTrue(b < 1.5 * a, "the edge shows: " + b + " beside " + a);
    }

    @Test
    void aGrainIsStoredAndSentAndAnEvenMarkIsStoredAsBefore() {
        final Drawing.Mark m = new Drawing.Mark(1, 0.5F, Blend.dark(0.4F), Blend.DARKEN, 0.3F);
        final JsonObject j = Drawing.Mark.CODEC.encodeStart(JsonOps.INSTANCE, m).getOrThrow().getAsJsonObject();
        assertEquals(m, Drawing.Mark.CODEC.parse(JsonOps.INSTANCE, j).getOrThrow());
        final ByteBuf b = Unpooled.buffer();
        Drawing.Mark.STREAM_CODEC.encode(b, m);
        assertEquals(m, Drawing.Mark.STREAM_CODEC.decode(b));
        assertFalse(b.isReadable());
        final Drawing.Mark even = new Drawing.Mark(1, 0.5F, Blend.dark(0.4F), Blend.DARKEN);
        assertFalse(Drawing.Mark.CODEC.encodeStart(JsonOps.INSTANCE, even).getOrThrow().toString().contains("grain"));
        assertThrows(IllegalArgumentException.class, () -> new Drawing.Mark(0, 1, -1, Blend.TINT, 0.3F));
        assertThrows(IllegalArgumentException.class, () -> new Drawing.Mark(0, 1, -1, Blend.DARKEN, 1.1F));
        assertThrows(IllegalArgumentException.class, () -> new Drawing.Mark(0, 1, -1, Blend.DARKEN, Float.NaN));
    }
}
