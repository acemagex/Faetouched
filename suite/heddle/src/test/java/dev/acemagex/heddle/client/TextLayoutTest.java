package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.api.client.TextSize;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.StringSplitter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** Where the rows of a text stand, and where the text stands in the world (0.25.0). Every letter of the font here is 6 pixels wide. */
class TextLayoutTest {

    private static final Anchor WALL = new Anchor.Face(new BlockPos(10, 20, 30), Direction.NORTH, 0.5F, 0.5F);
    private static final StringSplitter FONT = new StringSplitter((letter, style) -> 6F);
    private static final int SHEET = 0xC0202020;

    /** A row is a tenth of a block high, so a pixel is a hundredth. */
    private static Drawing.Text text(final float width, final String... lines) {
        return Drawing.Text.of("words", WALL, List.of(lines).stream().map(l -> (Component) Component.literal(l)).toList(), width, 0.1F);
    }

    private static TextLayout<String> lay(final Drawing.Text t) {
        return TextLayout.of(t, (line, room) -> FONT.splitLines(line, room, Style.EMPTY).stream().map(FormattedText::getString).toList(), s -> 6 * s.length(), "");
    }

    private static List<String> words(final TextLayout<String> l) {
        return l.rows().stream().map(TextLayout.Row::words).toList();
    }

    @Test
    void aLineThatIsTooLongGoesOnInTheNextRow() {
        // 60 pixels: ten letters
        final TextLayout<String> l = lay(text(0.6F, "a pale oak staff", "x"));
        assertEquals(List.of("a pale oak", "staff", "x"), words(l));
        assertEquals(List.of(0F, 10F, 20F), l.rows().stream().map(TextLayout.Row::y).toList());
        assertEquals(30F, l.bottom());
        assertEquals(List.of("a pale", "oak staff"), words(lay(text(0.59F, "a pale oak staff"))), "nine letters");
    }

    @Test
    void anEmptyLineIsAnEmptyRow() {
        assertEquals(List.of("a", "", "b"), words(lay(text(1, "a", "", "b"))));
    }

    @Test
    void wordsStartAtTheLeftEdgeOrStandInTheMiddle() {
        final TextLayout<String> left = lay(text(1, "abcd", "ab"));
        assertEquals(List.of(-50F, -50F), left.rows().stream().map(TextLayout.Row::x).toList());
        assertEquals(-50F, left.left());
        assertEquals(-26F, left.right(), "as wide as its widest row");
        final TextLayout<String> middle = lay(text(1, "abcd", "ab").withCentred(true));
        assertEquals(List.of(-12F, -6F), middle.rows().stream().map(TextLayout.Row::x).toList());
        assertEquals(-12F, middle.left());
        assertEquals(12F, middle.right());
    }

    @Test
    void aBackingReachesPastTheWordsAndNeverPastTheWidth() {
        // 64 pixels, 2 of them on each side for the sheet: ten letters again
        final TextLayout<String> l = lay(text(0.64F, "a pale oak staff").withBacking(SHEET));
        assertEquals(List.of("a pale oak", "staff"), words(l));
        assertEquals(-32F, l.left());
        assertEquals(32F, l.right());
        assertEquals(2F, l.rows().get(0).y());
        assertEquals(24F, l.bottom());
        assertEquals(List.of("a pale", "oak staff"), words(lay(text(0.63F, "a pale oak staff").withBacking(SHEET))));
        assertEquals(20F, lay(text(0.64F, "a pale oak staff").withBacking(0x00FFFFFF)).bottom(), "a sheet nobody can see takes no room");
    }

    @Test
    void theSizeIsInBlocksWithThePosesScale() {
        final Drawing.Text t = text(0.64F, "a pale oak staff").withBacking(SHEET);
        same(new TextSize(2, -0.32F, 0.64F, 0.24F), lay(t).size(t));
        assertEquals(0.32F, lay(t).size(t).right(), 1e-5F);
        final Drawing.Text twice = t.withPose(PropPose.DEFAULT.withScale(2));
        same(new TextSize(2, -0.64F, 1.28F, 0.48F), lay(twice).size(twice));
        final Drawing.Text left = text(1, "abcd");
        same(new TextSize(1, -0.5F, 0.24F, 0.1F), lay(left).size(left));
    }

    private static void same(final TextSize want, final TextSize is) {
        assertEquals(want.rows(), is.rows());
        assertEquals(want.left(), is.left(), 1e-5F);
        assertEquals(want.width(), is.width(), 1e-5F);
        assertEquals(want.height(), is.height(), 1e-5F);
    }

    /** Where a point of the text's pixels is in the world, seen from {@code cam}. */
    private static Vec3 at(final Drawing.Text t, final float x, final float y, final float z, final Vec3 cam) {
        return at(t, x, y, z, 0, cam);
    }

    private static AnchorFrame.Frame posed(final Drawing.Text t) {
        return TextDraw.posed(t.at() instanceof Anchor.Face f ? AnchorFrames.of(f) : AnchorFrames.of((Anchor.Point) t.at()), t);
    }

    private static Vec3 at(final Drawing.Text t, final float x, final float y, final float z, final double lift, final Vec3 cam) {
        final PoseStack pose = new PoseStack();
        TextDraw.place(pose, posed(t), t, lift, cam);
        final Vector3f p = pose.last().pose().transformPosition(new Vector3f(x, y, z));
        return new Vec3(p.x, p.y, p.z).add(cam);
    }

    private static void near(final Vec3 want, final Vec3 is, final String what) {
        assertTrue(want.distanceTo(is) < 1e-4, what + ": " + is + ", not " + want);
    }

    @Test
    void onEveryFaceTheWordsReadAsATextureThereDoes() {
        final Vec3 cam = new Vec3(3, 4, 5);
        for (final Direction face : Direction.values()) {
            final Anchor.Face f = new Anchor.Face(new BlockPos(10, 20, 30), face, 0.5F, 0.25F);
            final Drawing.Text t = new Drawing.Text("words", f, PropPose.DEFAULT, List.of(Component.literal("a")), 1, 0.1F, false, -1, 0);
            near(f.world(), at(t, 0, 0, 0, cam), face + ": the middle of the top edge");
            near(new Anchor.Face(f.pos(), face, 0.75F, 0.25F).world(), at(t, 25, 0, 0, cam), face + ": to the right");
            near(new Anchor.Face(f.pos(), face, 0.5F, 0.75F).world(), at(t, 0, 50, 0, cam), face + ": down");
            near(f.world().add(Vec3.atLowerCornerOf(face.getNormal()).scale(0.1)), at(t, 0, 0, 10, cam), face + ": toward the reader");
        }
    }

    @Test
    void inTheAirATurnOf90StandsThemUpright() {
        final Vec3 here = new Vec3(1, 2, 3);
        final Anchor.Point point = new Anchor.Point(ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), here, Optional.empty());
        for (final float yaw : new float[] {0, 30, 90, 200}) {
            final Drawing.Text t = new Drawing.Text("page", point, PropPose.DEFAULT.withTurn(new Vector3f(90, yaw, 0)), List.of(Component.literal("a")), 1, 0.1F, false, -1, 0);
            final double r = Math.toRadians(yaw);
            near(here.add(Math.cos(r), 0, -Math.sin(r)), at(t, 100, 0, 0, Vec3.ZERO), yaw + ": rows are level");
            near(here.add(0, -1, 0), at(t, 0, 100, 0, Vec3.ZERO), yaw + ": the next row is below");
            near(here.add(Math.sin(r), 0, Math.cos(r)), at(t, 0, 0, 100, Vec3.ZERO), yaw + ": it faces that way");
        }
    }

    /** An upright page in the air at {@code pos}, {@code rows} rows of a tenth of a block, turned to {@code yaw}. */
    private static Drawing.Text page(final Vec3 pos, final int rows, final float yaw) {
        return new Drawing.Text("page", new Anchor.Point(ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), pos, Optional.empty()),
                PropPose.DEFAULT.withTurn(new Vector3f(90, yaw, 0)), java.util.Collections.nCopies(rows, Component.literal("a")), 1, 0.1F, true, -1, 0);
    }

    @Test
    void thePoseMovesAndScalesTheWords() {
        final Vec3 offset = new Vec3(0.1, 0.2, 0.3);
        final Drawing.Text t = text(1, "a").withPose(PropPose.DEFAULT.withOffset(offset).withScale(2));
        near(AnchorFrames.toWorld(AnchorFrames.of((Anchor.Face) WALL), offset.add(0.2, 0, 0.4)), at(t, 10, 20, 0, Vec3.ZERO), "ten pixels right and twenty down, at twice the size");
    }

    @Test
    void theSheetLiesOverEveryLayerAndTheLettersOverTheSheet() {
        for (final Layer l : Layer.values()) assertTrue(TextDraw.SHEET > l.lift(), l.name());
        assertTrue(TextDraw.LETTERS > TextDraw.SHEET);
        near(((Anchor.Face) WALL).world().add(0, 0, -0.25), at(text(1, "a"), 0, 0, 0, 0.25, Vec3.ZERO), "a lift is toward the reader");
    }

    @Test
    void theSheetShowsItsFrontToTheReader() {
        final Drawing.Text t = text(1, "a");
        final float[][] c = TextDraw.corners(-10, 0, 10, 20);
        final Vec3[] w = new Vec3[4];
        for (int i = 0; i < 4; i++) w[i] = at(t, c[i][0], c[i][1], 0, Vec3.ZERO);
        // the game draws what is turned to the left as it is written; the wall faces north
        assertTrue(w[1].subtract(w[0]).cross(w[2].subtract(w[1])).z < 0);
        assertTrue(w[2].subtract(w[1]).cross(w[3].subtract(w[2])).z < 0);
    }

    @Test
    void aTextIsAsFarAsItsMiddle() {
        // two blocks high, its top a block over the eye: its top edge is farther than the label behind it
        final Drawing.Text page = page(new Vec3(0, 1, 2), 20, 180), label = page(new Vec3(0, 0, 2.1), 1, 180);
        near(new Vec3(0, 0, 2), TextDraw.middle(posed(page), page, lay(page)), "the page's middle");
        assertTrue(TextDraw.middle(posed(page), page, lay(page)).lengthSqr() < TextDraw.middle(posed(label), label, lay(label)).lengthSqr());
        final Drawing.Text left = text(1, "abcd");
        near(at(left, -38, 5, 0, Vec3.ZERO), TextDraw.middle(posed(left), left, lay(left)), "of the words, not of the space they stand in");
    }

    @Test
    void fromBehindThereIsNothingToSee() {
        final AnchorFrame.Frame page = posed(page(new Vec3(0, 1, 2), 3, 180));
        assertTrue(TextDraw.faces(page, Vec3.ZERO));
        assertTrue(TextDraw.faces(page, new Vec3(5, -3, 1.9)));
        assertFalse(TextDraw.faces(page, new Vec3(0, 1, 2.1)));
    }

    @Test
    void aTextAtAZonesPointNeedsAZone() {
        final SceneService scenes = new SceneService();
        final ResourceLocation id = ResourceLocation.fromNamespaceAndPath("heddle", "words");
        scenes.register(id, new SceneListener() { });
        final TargetIdentity block = TargetIdentity.of(id, ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(BlockPos.ZERO));
        final Drawing.Text t = Drawing.Text.of("words", new Anchor.ZonePoint(new Vec3(1, 0, 1), Direction.UP), List.of(Component.literal("a")), 1, 0.1F);
        assertThrows(IllegalArgumentException.class, () -> scenes.put(id, Scene.of(block).withDrawings(List.of(t))));
    }

    @Test
    void thePosesPivotIsNotUsed() {
        final Drawing.Text t = text(1, "a");
        near(at(t, 7, 8, 0, Vec3.ZERO), at(t.withPose(new PropPose(Vec3.ZERO, new Vector3f(), 1, new Vec3(3, 4, 5))), 7, 8, 0, Vec3.ZERO), "the same place");
    }
}
