package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.api.client.SceneLook;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Scenes in front of the world (0.27.0): what can be told without a game. How they look is told by pictures. */
class SceneFrontTest {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("heddle", "ring");

    private final SceneService scenes = new SceneService();
    /** Stands for the buffer source's own. */
    private final VertexConsumer real = AlphaBuffers.NOWHERE.getBuffer(null);

    @BeforeEach
    void register() {
        scenes.register(ID, new SceneListener() { });
    }

    private static Scene scene(final int x, final String... props) {
        final List<PropLine> lines = new ArrayList<>();
        for (final String key : props) {
            lines.add(PropLine.of(key, new PropModel.Model(ResourceLocation.fromNamespaceAndPath("heddle", "heddle_prop/" + key)),
                    new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F), PropPose.DEFAULT, ""));
        }
        return Scene.of(TargetIdentity.of(ID, ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")),
                new TargetId.AtBlock(new BlockPos(x, 0, 0)))).withProps(lines);
    }

    private List<Scene> front() {
        return scenes.front().stream().map(s -> s.scene).toList();
    }

    // ---------- the switch ----------

    @Test
    void onlyASceneThatAsksIsInFront() {
        scenes.put(ID, scene(1));
        assertEquals(List.of(), front());
        scenes.put(ID, scene(2), SceneLook.FRONT);
        scenes.put(ID, scene(3), new SceneLook(false, true));
        assertEquals(List.of(scene(2)), front());
        assertEquals(3, scenes.live().size(), "all three are drawn and picked");
    }

    @Test
    void eachPutAsksAnew() {
        scenes.put(ID, scene(1), SceneLook.FRONT);
        scenes.put(ID, scene(1));
        assertEquals(List.of(), front());
        scenes.put(ID, scene(1), SceneLook.FRONT);
        assertEquals(1, front().size());
        scenes.remove(ID, scene(1).target());
        assertEquals(List.of(), front());
    }

    @Test
    void aFailedSceneIsNotInFrontUntilItIsRemoved() {
        scenes.put(ID, scene(1), SceneLook.FRONT);
        scenes.put(ID, scene(2), SceneLook.FRONT);
        scenes.fail(ID, scene(1).target(), "a test", new IllegalStateException("on purpose"));
        assertEquals(List.of(scene(2)), front());
        scenes.put(ID, scene(1), SceneLook.FRONT);
        assertEquals(List.of(scene(2)), front());
        scenes.remove(ID, scene(1).target());
        scenes.put(ID, scene(1), SceneLook.FRONT);
        assertEquals(2, front().size());
    }

    /** A prop drawn by GeckoLib stays among the blocks: each prop is drawn in one of the two passes. */
    @Test
    void aPropIsDrawnOnlyWhereItIsTaken() {
        final SceneService.Shown s = (SceneService.Shown) scenes.put(ID, scene(1, "geo", "plain"), SceneLook.FRONT);
        final List<String> drawn = new ArrayList<>();
        final MultiBufferSource frame = type -> null;
        for (final boolean front : new boolean[] {false, true}) {
            s.drawProps(new PoseStack(), frame, new SceneService.PropDraw() {
                @Override
                public boolean draw(final PropLine p, final MultiBufferSource to) {
                    if (to == frame) drawn.add(p.key() + " " + front);
                    return true;
                }

                @Override
                public boolean takes(final PropLine p) {
                    return front != p.key().equals("geo");
                }
            });
        }
        assertEquals(List.of("geo false", "plain true"), drawn);
    }

    @Test
    void entitiesAndGeckoLibModelsStayAmongTheBlocks() {
        assertTrue(SceneDraw.goesInFront(SceneLook.FRONT, false, false));
        assertFalse(SceneDraw.goesInFront(SceneLook.FRONT, true, false));
        assertFalse(SceneDraw.goesInFront(SceneLook.FRONT, false, true));
        assertFalse(SceneDraw.goesInFront(new SceneLook(false, true), false, false));
    }

    // ---------- when a frame breaks ----------

    @Test
    void onlyFramesThatBreakInARowStopTheScenes() {
        final FrontDraw.Strikes s = new FrontDraw.Strikes();
        for (int round = 0; round < 3; round++) {
            for (int i = 1; i < FrontDraw.Strikes.MOST; i++) assertFalse(s.out());
            s.clear();
        }
        for (int i = 1; i < FrontDraw.Strikes.MOST; i++) assertFalse(s.out());
        assertTrue(s.out());
        assertFalse(s.out(), "it begins anew");
    }

    // ---------- what is written when ----------

    /** It goes where its item goes. */
    @Test
    void aGlintIsAGlintHoweverTheGameSortsIt() {
        assertEquals(FrontPass.Kind.GLINT, FrontPass.Kind.of(true, true));
        assertEquals(FrontPass.Kind.GLINT, FrontPass.Kind.of(true, false));
        assertEquals(FrontPass.Kind.SEE_THROUGH, FrontPass.Kind.of(false, true));
        assertEquals(FrontPass.Kind.SOLID, FrontPass.Kind.of(false, false));
    }

    @Test
    void aSolidPropIsWrittenOnce() {
        final FrontPass p = new FrontPass();
        assertSame(real, p.first(FrontPass.Kind.GLINT, () -> real));
        assertSame(real, p.first(FrontPass.Kind.SOLID, () -> real));
        assertFalse(p.again());
    }

    @Test
    void whatIsSeeThroughWaitsAndTakesItsGlintWithIt() {
        final FrontPass p = new FrontPass();
        p.first(FrontPass.Kind.GLINT, () -> real);
        assertNotSame(real, p.first(FrontPass.Kind.SEE_THROUGH, () -> real), "measured first");
        assertTrue(p.again());
        assertSame(real, p.second(FrontPass.Kind.SEE_THROUGH, () -> real));
        assertSame(real, p.second(FrontPass.Kind.GLINT, () -> real));
    }

    @Test
    void solidPartsAndTheirGlintAreNotWrittenAgain() {
        final FrontPass p = new FrontPass();
        p.first(FrontPass.Kind.SOLID, () -> real);
        p.first(FrontPass.Kind.SEE_THROUGH, () -> real);
        assertNotSame(real, p.second(FrontPass.Kind.SOLID, () -> real));
        assertNotSame(real, p.second(FrontPass.Kind.GLINT, () -> real), "it would shine twice as bright");
        assertSame(real, p.second(FrontPass.Kind.SEE_THROUGH, () -> real));
    }

    /** By the middle of what was written, not by the model's origin: a thin sheet may stand anywhere in its block. */
    @Test
    void howFarItIsGoesByItsMiddle() {
        final FrontPass p = new FrontPass();
        assertEquals(0, p.distance());
        p.first(FrontPass.Kind.SEE_THROUGH, () -> real).addVertex(-1, 0, 3);
        p.first(FrontPass.Kind.SEE_THROUGH, () -> real).addVertex(1, 4, 5);
        assertEquals(4 + 16, p.distance(), 1e-6);
    }

    @Test
    void anEnchantedItemsTwoBuffersAreTwoObjects() {
        final FrontPass p = new FrontPass();
        assertNotSame(p.first(FrontPass.Kind.SEE_THROUGH, () -> real), p.first(FrontPass.Kind.SEE_THROUGH, () -> real));
    }

    // ---------- the cost ----------

    @Test
    void theCostIsTheMiddleFramesOfTheLastOnes() {
        final FrameCost c = new FrameCost();
        assertEquals(0, c.middle());
        c.add(90_000_000);
        c.add(1_000_000);
        c.add(2_000_000);
        assertEquals(2, c.middle(), 1e-9);
        for (int i = 0; i < 3 * FrameCost.FRAMES; i++) c.add(5_000_000);
        assertEquals(5, c.middle(), 1e-9);
        assertEquals(FrameCost.FRAMES, c.frames());
        c.clear();
        assertEquals(0, c.frames());
    }
}
