package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.api.client.SceneLook;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

/** A scene's tint and alpha (0.33.0): what can be told without a game. How they look is told by pictures. */
class SceneTintTest {

    private static final int BLUE = 0xB28DB4FA;

    // ---------- the look ----------

    @Test
    void aLookWithoutATintDrawsAsBefore() {
        for (final SceneLook look : List.of(SceneLook.USUAL, SceneLook.FRONT, new SceneLook(false, true))) {
            assertEquals(0, look.tint());
            assertEquals(1F, look.alpha());
        }
    }

    @Test
    void eachPartOfALookIsChangedByItself() {
        assertEquals(new SceneLook(true, true, BLUE, 0.5F), SceneLook.FRONT.withTint(BLUE).withAlpha(0.5F));
        assertEquals(new SceneLook(false, true, BLUE, 0.5F), new SceneLook(false, true).withAlpha(0.5F).withTint(BLUE));
    }

    @Test
    void anAlphaIsAShare() {
        for (final float wrong : new float[] {-0.01F, 1.01F, Float.NaN}) {
            assertThrows(IllegalArgumentException.class, () -> SceneLook.USUAL.withAlpha(wrong));
        }
    }

    @Test
    void aShownSceneChangesItsLookUntilTheNextPutOrItsEnd() {
        final SceneService scenes = new SceneService();
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("heddle", "tint");
        scenes.register(id, new SceneListener() { });
        final Scene scene = Scene.of(TargetIdentity.of(id, ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")),
                new TargetId.AtBlock(BlockPos.ZERO)));
        final SceneHandle first = scenes.put(id, scene, SceneLook.USUAL);
        final SceneLook blue = SceneLook.FRONT.withTint(BLUE);
        first.look(blue);
        assertEquals(blue, scenes.live().getFirst().look);
        assertEquals(1, scenes.front().size(), "the whole look changes, not the tint alone");
        scenes.put(id, scene);
        assertEquals(SceneLook.USUAL, scenes.live().getFirst().look);
        first.look(blue);
        assertEquals(SceneLook.USUAL, scenes.live().getFirst().look, "an old handle does nothing");
        assertThrows(NullPointerException.class, () -> scenes.get(id, scene.target()).orElseThrow().look(null));
    }

    // ---------- the picture ----------

    private final Map<Integer, Integer> picture = new HashMap<>();
    private int painted;
    private final TintBook book = new TintBook((place, argb) -> {
        picture.put(place, argb);
        painted++;
    });

    @Test
    void aColourIsPaintedOnceAndKeepsItsPlace() {
        final int place = book.place(BLUE);
        assertNotEquals(place, book.place(0xB2FF0000));
        assertEquals(place, book.place(BLUE));
        assertEquals(2, painted);
        assertEquals(BLUE, picture.get(place));
    }

    /** A script may give another colour each frame, for ever. */
    @Test
    void aFullPictureLetsGoOfTheColourNotAskedForTheLongest() {
        final int first = book.place(1);
        final int second = book.place(2);
        for (int c = 3; c <= TintBook.PLACES; c++) book.place(c);
        book.place(1);
        assertEquals(second, book.place(1000), "the first was asked for again since");
        assertEquals(first, book.place(1));
        assertEquals(1000, picture.get(second));
        assertEquals(2, picture.get(book.place(2)), "one let go of is painted anew");
        for (int c = 2000; c < 5000; c++) {
            final int place = book.place(c);
            assertEquals(c, picture.get(place));
            assertEquals(true, place >= 0 && place < TintBook.PLACES);
        }
    }

    @Test
    void everyPlaceIsAPixelOfItsOwn() {
        final var seen = new HashSet<List<Integer>>();
        for (int c = 1; c <= TintBook.PLACES; c++) {
            final int place = book.place(c);
            seen.add(List.of(TintBook.u(place), TintBook.v(place)));
        }
        assertEquals(TintBook.PLACES, seen.size());
        for (final List<Integer> at : seen) for (final int n : at) assertEquals(true, n >= 0 && n < TintBook.SIDE);
    }

    /** What the game's entity shader makes of the pixel: {@code mix(overlay.rgb, colour.rgb, overlay.a)}. */
    @Test
    void thePixelLaysTheTintOverTheTexture() {
        final int pixel = TintBook.pixel(0x40FF8000);
        assertEquals(0xBF, pixel >>> 24, "a quarter of tint leaves three quarters of the texture");
        assertEquals(0xFF, pixel & 0xFF, "red");
        assertEquals(0x80, pixel >> 8 & 0xFF, "green");
        assertEquals(0x00, pixel >> 16 & 0xFF, "blue");
        assertEquals(0, TintBook.pixel(0xFF123456) >>> 24, "at full strength nothing of it stays");
    }

    // ---------- the corners ----------

    @Test
    void everyCornerNamesTheTintAndKeepsTheRest() {
        final List<String> written = new ArrayList<>();
        final VertexConsumer to = new AlphaBuffers.Named(new Noted(written), 3, 5);
        to.addVertex(1, 2, 3).setColor(10, 20, 30, 40).setUv(0.5F, 0.25F).setUv1(0, 10).setUv2(7, 8).setNormal(0, 1, 0);
        assertEquals(List.of("at 1.0 2.0 3.0", "colour 10 20 30 40", "uv 0.5 0.25", "overlay 3 5", "light 7 8", "normal 0.0 1.0 0.0"), written);
    }

    // ---------- the order of the faces ----------

    /** A face square to the way one looks along, so far off; its red tells it. */
    private static void face(final VertexConsumer to, final float far, final int red) {
        for (final float[] c : new float[][] {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}}) {
            to.addVertex(c[0], c[1], far).setColor(red, 2, 3, 200).setUv(c[0], c[1]).setUv1(3, 5).setUv2(240, 230).setNormal(0, 0, -1);
        }
    }

    private static List<String> drawn(final FaceSort faces) {
        final List<String> written = new ArrayList<>();
        faces.drawTo(new Noted(written));
        return written;
    }

    private static List<String> colours(final List<String> written) {
        return written.stream().filter(s -> s.startsWith("colour")).map(s -> s.split(" ")[1]).toList();
    }

    @Test
    void theFarthestFaceIsDrawnFirstWhole() {
        final FaceSort faces = new FaceSort();
        face(faces.begin(), 2, 10);
        face(faces.begin(), -9, 20);
        face(faces, 4, 30);
        final List<String> written = drawn(faces);
        assertEquals(List.of("20", "20", "20", "20", "30", "30", "30", "30", "10", "10", "10", "10"), colours(written));
        assertEquals(List.of("at -1.0 -1.0 -9.0", "colour 20 2 3 200", "uv -1.0 -1.0", "overlay 3 5", "light 240 230", "normal 0.0 0.0 -1.0"), written.subList(0, 6));
        assertEquals("at 1.0 -1.0 -9.0", written.get(6));
        assertEquals(List.of(), drawn(faces), "each frame begins empty");
    }

    @Test
    void facesEquallyFarKeepTheOrderTheyWereWrittenIn() {
        final FaceSort faces = new FaceSort();
        for (int red = 1; red <= 5; red++) face(faces, 3, red);
        assertEquals(List.of("1", "2", "3", "4", "5"), colours(drawn(faces)).stream().distinct().toList());
    }

    /** A prop that throws halfway through a face must not shift the corners of those after it. */
    @Test
    void anUnfinishedFaceIsLeftOut() {
        final FaceSort faces = new FaceSort();
        face(faces.begin(), 2, 10);
        faces.addVertex(0, 0, 50).setColor(99, 0, 0, 0);
        face(faces.begin(), 4, 30);
        faces.addVertex(0, 0, 50).setColor(99, 0, 0, 0);
        assertEquals(List.of("30", "10"), colours(drawn(faces)).stream().distinct().toList());
    }

    @Test
    void thereIsRoomForAsManyFacesAsAreWritten() {
        final FaceSort faces = new FaceSort();
        for (int i = 0; i < 3000; i++) face(faces, 1 + i, i % 250);
        final List<String> reds = colours(drawn(faces));
        assertEquals(12000, reds.size());
        for (int i = 0; i < 3000; i++) assertEquals(String.valueOf((2999 - i) % 250), reds.get(4 * i));
    }

    private record Noted(List<String> out) implements VertexConsumer {
        private VertexConsumer note(final String s) {
            out.add(s);
            return this;
        }

        @Override
        public VertexConsumer addVertex(final float x, final float y, final float z) {
            return note("at " + x + " " + y + " " + z);
        }

        @Override
        public VertexConsumer setColor(final int r, final int g, final int b, final int a) {
            return note("colour " + r + " " + g + " " + b + " " + a);
        }

        @Override
        public VertexConsumer setUv(final float u, final float v) {
            return note("uv " + u + " " + v);
        }

        @Override
        public VertexConsumer setUv1(final int u, final int v) {
            return note("overlay " + u + " " + v);
        }

        @Override
        public VertexConsumer setUv2(final int u, final int v) {
            return note("light " + u + " " + v);
        }

        @Override
        public VertexConsumer setNormal(final float x, final float y, final float z) {
            return note("normal " + x + " " + y + " " + z);
        }
    }
}
