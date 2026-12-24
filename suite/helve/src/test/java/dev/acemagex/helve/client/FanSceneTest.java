package dev.acemagex.helve.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.helve.api.Fan;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.junit.jupiter.api.Test;

/** The ring in the world: what stands before what, and that all of it faces the eye. How it looks is told by pictures. */
class FanSceneTest {

    private static final ResourceKey<Level> WHERE = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    private static final TargetIdentity TARGET = TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("helve", "fan"), WHERE, new TargetId.AtBlock(BlockPos.ZERO));
    private static final Anchor MIDDLE = new Anchor.Point(WHERE, new Vec3(0.5, 1, 0.5));
    private static final PropModel ICON = new PropModel.Model(ResourceLocation.fromNamespaceAndPath("helve", "heddle_prop/any"));

    /** As a fan opens for somebody who looks that way. */
    private static FanScene.Facing facing(final Vec3 look) {
        final Vec3 ahead = look.normalize();
        final Vec3 right = ahead.horizontalDistance() < 0.1 ? new Vec3(-1, 0, 0) : new Vec3(-ahead.z, 0, ahead.x).normalize();
        return new FanScene.Facing(ahead, right, right.cross(ahead));
    }

    private static final List<FanScene.Facing> WAYS = List.of(facing(new Vec3(0, 0, 1)), facing(new Vec3(1, 0, 0)), facing(new Vec3(-0.6, -0.8, 0.4)), facing(new Vec3(0.3, 0.7, -0.5)),
            facing(new Vec3(0, -1, 0)), facing(new Vec3(0, 1, 0)));

    private static Scene ring(final FanScene.Facing f, final int n, final int looked) {
        final List<FanScene.Thing> things = new ArrayList<>();
        for (int i = 0; i < n; i++) things.add(new FanScene.Thing(ICON, i == 1 ? Component.empty() : Component.literal("x" + i), i == 2));
        return FanScene.of(TARGET, MIDDLE, f, new FanRing(n, 0), things, looked);
    }

    private static double near(final FanScene.Facing f, final Vec3 offset) {
        return -offset.dot(f.ahead());
    }

    @Test
    void theSheetIsBehindTheWordsAreBeforeAndEachChoiceHasItsOwn() {
        for (final FanScene.Facing f : WAYS) {
            final Scene s = ring(f, 9, 3);
            assertEquals(18, s.props().size());
            for (int i = 0; i < 9; i++) {
                final PropLine icon = s.prop("choice" + i).orElseThrow();
                final PropLine sheet = s.prop("sheet" + i).orElseThrow();
                final double half = icon.pose().scale() / 2;
                assertTrue(near(f, sheet.pose().offset()) < near(f, icon.pose().offset()) - half, "a sheet cuts into its choice");
                assertTrue(sheet.alpha() < 1);
                assertEquals(i == 2 ? 0.35F : 1, icon.alpha());
                assertEquals(i != 1, s.drawing("tag" + i).isPresent(), "a tag only where there is one");
                assertEquals(i == 2, s.drawing("mark" + i).isPresent(), "a mark on what can't be had, never colour alone");
                s.drawing("tag" + i).ifPresent(d -> assertTrue(near(f, ((Drawing.Text) d).pose().offset()) > near(f, icon.pose().offset()) + half, "a choice hides its tag"));
            }
        }
    }

    @Test
    void allOfItFacesTheEyeUpright() {
        for (final FanScene.Facing f : WAYS) {
            final Scene s = ring(f, 5, -1);
            for (final PropLine p : s.props()) {
                same(f.ahead().reverse(), p.pose().rotation(), new Vector3f(0, 0, 1));
                same(f.up(), p.pose().rotation(), new Vector3f(0, 1, 0));
            }
            for (final Drawing d : s.drawings()) {
                final Quaternionf turn = ((Drawing.Text) d).pose().rotation();
                same(f.ahead().reverse(), turn, new Vector3f(0, 1, 0));   // the side it is read from
                same(f.up(), turn, new Vector3f(0, 0, -1));               // where its first row is
            }
        }
    }

    private static void same(final Vec3 want, final Quaternionf turn, final Vector3f way) {
        final Vector3f is = turn.transform(way);
        assertEquals(0, want.distanceTo(new Vec3(is.x, is.y, is.z)), 1e-4, "want " + want + ", is " + is);
    }

    @Test
    void sheetsDoNotOverlapHoweverManyThereAre() {
        for (int n = 1; n <= Fan.MAX_CHOICES; n++) {
            for (int middle = -1; middle <= 0; middle++) {
                final FanRing r = new FanRing(n, middle);
                for (final FanRing.Spot a : r.spots()) for (final FanRing.Spot b : r.spots()) {
                    if (a != b) assertTrue(Math.hypot(a.right() - b.right(), a.up() - b.up()) >= r.sheet(), n + " choices, middle " + middle);
                }
                assertTrue(r.sheet() > FanScene.ICON, "a sheet is seen round its choice");
            }
        }
    }

    @Test
    void theOneLookedAtIsLarger() {
        final Scene s = ring(WAYS.get(0), 4, 2);
        assertTrue(s.prop("choice2").orElseThrow().pose().scale() > s.prop("choice1").orElseThrow().pose().scale());
        assertEquals(s.prop("sheet2").orElseThrow().pose().scale(), s.prop("sheet1").orElseThrow().pose().scale());
    }
}
