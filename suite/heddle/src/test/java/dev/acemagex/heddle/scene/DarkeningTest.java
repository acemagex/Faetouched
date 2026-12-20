package dev.acemagex.heddle.scene;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.RibbonPoint;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/**
 * 0.19.0 (B-219, the author on the vein's chiselled line: "the tint seems to be more of a full overlay, when it should
 * just be darkening the color of the pixels underneath it"): the numbers a darkened drawing is drawn with, its forms, and
 * the order drawings go in. The draw itself needs a running client.
 */
class DarkeningTest {

    /** What the game's crack blend leaves of a surface channel: 2 * source * surface, at most full. */
    private static double laid(final int source, final int shift, final double surface) {
        return Math.min(1, 2 * ((source >> shift) & 0xFF) / 255.0 * surface);
    }

    @Test
    void theSurfaceKeepsWhatTheStrengthLeaves() {
        for (final float strength : new float[] {0.1F, 0.25F, 0.45F, 0.65F, 1F}) {
            final int source = Darkening.source(Blend.dark(strength));
            assertEquals(0xFF, source >>> 24, "opaque, or the crack shader drops it");
            for (final double surface : new double[] {0.05, 0.3, 0.9}) {
                for (final int shift : new int[] {16, 8, 0}) assertEquals(surface * (1 - strength), laid(source, shift, surface), 0.006);
            }
        }
    }

    @Test
    void aColourDarkensItsOwnChannels() {
        final int source = Darkening.source(0x80FF8000);   // half strength toward orange
        assertEquals(1.0, laid(source, 16, 1), 0.006, "red kept");
        assertEquals(1 - 128 / 255.0 * (1 - 128 / 255.0), laid(source, 8, 1), 0.006);
        assertEquals(1 - 128 / 255.0, laid(source, 0, 1), 0.006);
    }

    @Test
    void nothingIsEverBrightened() {
        assertEquals(Darkening.NEUTRAL, Darkening.source(0));
        assertEquals(Darkening.NEUTRAL, Darkening.source(0xFFFFFFFF));
        for (int a = 0; a < 256; a++) {
            final int s = Darkening.source(a << 24 | 0xC08040);
            for (final int shift : new int[] {16, 8, 0}) assertTrue(((s >> shift) & 0xFF) <= 0x7F);
        }
        assertThrows(IllegalArgumentException.class, () -> Blend.dark(1.1F));
        assertThrows(IllegalArgumentException.class, () -> Blend.dark(Float.NaN));
    }

    private static Anchor face() {
        return new Anchor.Face(new BlockPos(1, 2, 3), Direction.UP, 0.5F, 0.5F);
    }

    @Test
    void theBlendIsStoredAndSentAndATintIsStoredAsBefore() {
        final List<RibbonPoint> points = List.of(new RibbonPoint(face()), new RibbonPoint(face()));
        final Drawing ribbon = new Drawing.Ribbon("r", points, 0.1F, Blend.dark(0.4F), List.of(new Drawing.Mark(0, 1, -1),
                new Drawing.Mark(1, 1, Blend.dark(0.6F), Blend.DARKEN)), Layer.RIBBON, Blend.DARKEN);
        final Drawing decal = new Drawing.Decal("d", face(), ResourceLocation.withDefaultNamespace("textures/misc/white.png"), 1, 0, -1, Layer.DECAL, Blend.DARKEN);
        for (final Drawing d : List.of(ribbon, decal)) {
            final JsonObject j = Drawing.CODEC.encodeStart(JsonOps.INSTANCE, d).getOrThrow().getAsJsonObject();
            assertEquals("darken", j.get("blend").getAsString());
            assertEquals(d, Drawing.CODEC.parse(JsonOps.INSTANCE, j).getOrThrow());
            final ByteBuf b = Unpooled.buffer();
            Drawing.STREAM_CODEC.encode(b, d);
            assertEquals(d, Drawing.STREAM_CODEC.decode(b));
            assertFalse(b.isReadable());
        }
        // 0.18.3's constructors and stored form: a tint, with no word for it
        final Drawing plain = new Drawing.Ribbon("r", points, 0.1F, -1, List.of(new Drawing.Mark(0, 1, -1)), Layer.RIBBON);
        final JsonObject j = Drawing.CODEC.encodeStart(JsonOps.INSTANCE, plain).getOrThrow().getAsJsonObject();
        assertFalse(j.toString().contains("blend"));
        assertEquals(Blend.TINT, ((Drawing.Ribbon) Drawing.CODEC.parse(JsonOps.INSTANCE, j).getOrThrow()).marks().get(0).blend());
    }

    @Test
    void drawingsGoFromTheLowestLayerUpInTheOrderGiven() {
        record Put(String name, Layer layer) { }
        final List<Put> out = Darkening.byLayer(List.of(new Put("fill", Layer.FILL), new Put("a", Layer.RIBBON), new Put("mark", Layer.MARK),
                new Put("decal", Layer.DECAL), new Put("b", Layer.RIBBON), new Put("meter", Layer.METER)), Put::layer);
        assertEquals(List.of("decal", "a", "b", "mark", "meter", "fill"), out.stream().map(Put::name).toList());
    }

    @Test
    void theTestSceneFitsAnyFace() {
        // a lone block: every strip has to turn over its edges, and no walk may be asked to head along its face's normal
        final BlockPos at = new BlockPos(0, 64, 0);
        for (final Direction face : Direction.values()) {
            for (final Direction heading : Direction.values()) {
                if (heading.getAxis() == face.getAxis()) continue;
                final var scene = TestScenes.dark(TestScenes.atBlock(net.minecraft.world.level.Level.OVERWORLD, at), p -> p.equals(at),
                        new Anchor.Face(at, face, 0.9F, 0.9F), heading);
                assertEquals(9, scene.drawings().size());
            }
        }
    }
}
