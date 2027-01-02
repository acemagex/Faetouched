package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.client.OwnFace;
import java.util.List;
import java.util.function.Function;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.client.model.IQuadTransformer;
import org.junit.jupiter.api.Test;

/** What a face with a light of its own looks like to whoever knows nothing of it (suite/heddle/docs/own-faces.md). */
class OwnFaceTest {

    private static final int WHITE = -1;

    private static int light(final double lamp, final double sky) {
        return (int) Math.round(lamp * 16) | (int) Math.round(sky * 16) << 16;
    }

    private static BakedQuad plain(final int light, final float open, final int around) {
        final int[] v = new int[4 * IQuadTransformer.STRIDE];
        for (int c = 0; c < 4; c++) v[c * IQuadTransformer.STRIDE + IQuadTransformer.COLOR] = WHITE;
        final int[] before = v.clone();
        final BakedQuad out = OwnFace.lit(v, Direction.UP, null, true, null, new int[] {light, light, light, light}, new float[] {open, open, open, open}, around).plain();
        assertArrayEquals(before, v, "the face itself keeps its plain colour");
        return out;
    }

    private static int red(final BakedQuad q) {
        return q.getVertices()[IQuadTransformer.COLOR] & 0xFF;
    }

    private static int lamp(final BakedQuad q) {
        return q.getVertices()[IQuadTransformer.UV2] & 0xFFFF;
    }

    @Test
    void theOpenSkyLeavesItAsItIs() {
        final BakedQuad q = plain(light(0, 15), 1, light(0, 15));
        assertEquals(255, red(q));
        assertEquals(0, lamp(q));
    }

    @Test
    void theDarkerItsDayTheDarkerItsColour() {
        int last = 256;
        for (int l = 15; l >= 0; l--) {
            final int red = red(plain(light(0, l), 1, light(0, 15)));
            assertTrue(red <= last, "level " + l);
            last = red;
        }
        assertEquals(18, last, 1, "without any light one still sees one's hand");
    }

    /** At dusk in a wood the game darkens it already. */
    @Test
    void whatTheWorldOutsideLacksIsNotTakenTwice() {
        assertEquals(255, red(plain(light(0, 7), 1, light(0, 7))));
        assertTrue(red(plain(light(0, 4), 1, light(0, 7))) > red(plain(light(0, 4), 1, light(0, 15))));
    }

    @Test
    void aCornerIsDarkenedBesides() {
        assertEquals(153, red(plain(light(0, 15), 0.6f, light(0, 15))), 1);
    }

    /** The game multiplies the colour by the light of the lamp again: together they must give what the lamp gives. */
    @Test
    void aLampShinesAsBrightAsItIs() {
        final BakedQuad alone = plain(light(8, 0), 1, light(0, 15));
        assertEquals(15 * 16, lamp(alone), 1, "the colour holds all its darkness");
        final BakedQuad byDay = plain(light(8, 15), 1, light(0, 15));
        assertEquals(255, red(byDay));
        assertEquals(8 * 16, lamp(byDay), 1, "and by day its light does");
    }

    @Test
    void whatShinesByItselfDoesSoInTheDark() {
        final int[] v = new int[4 * IQuadTransformer.STRIDE];
        for (int c = 0; c < 4; c++) {
            v[c * IQuadTransformer.STRIDE + IQuadTransformer.COLOR] = WHITE;
            v[c * IQuadTransformer.STRIDE + IQuadTransformer.UV2] = light(15, 15);
        }
        final BakedQuad q = OwnFace.lit(v, Direction.UP, null, true, null, new int[4], new float[] {1, 1, 1, 1}, light(0, 15)).plain();
        assertEquals(255, red(q));
        assertEquals(15 * 16, lamp(q), 1);
    }

    @Test
    void oneThatOnlyShowsABlockIsAPlainFace() {
        final int[] v = new int[4 * IQuadTransformer.STRIDE];
        final BakedQuad q = new BakedQuad(v, -1, Direction.NORTH, null, false);
        final OwnFace f = OwnFace.showing(q, null);
        final List<BakedQuad> out = OwnFace.plain(List.of(f, q));
        assertEquals(BakedQuad.class, out.get(0).getClass());
        assertEquals(q, out.get(1));
        assertEquals(Direction.NORTH, out.get(0).getDirection());
        assertTrue(f.hasAmbientOcclusion(), "the game darkens its corners as before");
        assertFalse(plain(light(0, 15), 1, light(0, 15)).hasAmbientOcclusion(), "those of a lit one are darkened already");
    }

    /** Against the very Sodium that the build is compiled with: what the hook reaches into is there. */
    @Test
    void theSodiumHookFindsWhatItNeeds() throws ReflectiveOperationException {
        final Object hook = Class.forName("dev.acemagex.heddle.compat.sodium.client.SodiumFaces").getDeclaredConstructor().newInstance();
        assertInstanceOf(FaceHook.class, hook);
        final Function<String, Object> lighter = name -> {
            try {
                final var made = Class.forName(name).getDeclaredConstructor();
                made.setAccessible(true);
                return made.newInstance();
            } catch (final ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
        };
        assertEquals("FaceLighter", lighter.apply("dev.acemagex.heddle.compat.sodium.client.FaceLighter").getClass().getSimpleName());
    }
}
