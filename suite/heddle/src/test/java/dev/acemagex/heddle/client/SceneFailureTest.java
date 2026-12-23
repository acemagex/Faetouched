package dev.acemagex.heddle.client;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexMultiConsumer;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.GeoRef;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickSpec;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropModel;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.SceneListener;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.AABB;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** What one failure in a scene stops, and what it leaves alone (0.24.1). Two benches share one scene ID, as Helve's surfaces do. */
class SceneFailureTest {

    private static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("heddle", "benches");
    private static final TargetIdentity ONE = bench(1);
    private static final TargetIdentity TWO = bench(2);

    private final SceneService scenes = new SceneService();
    private final PoseStack pose = new PoseStack();
    /** The frame's own buffers. */
    private final MultiBufferSource frame = type -> null;
    private final Set<String> broken = new HashSet<>();
    /** What was drawn into the frame's buffers, and what into nothing first. */
    private final List<String> drawn = new ArrayList<>();
    private final List<String> tried = new ArrayList<>();
    private boolean near = true;

    @BeforeEach
    void register() {
        scenes.register(ID, new SceneListener() { });
    }

    private static TargetIdentity bench(final int x) {
        return TargetIdentity.of(ResourceLocation.fromNamespaceAndPath("heddle", "bench"),
                ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld")), new TargetId.AtBlock(new BlockPos(x, 0, 0)));
    }

    /** A prop called {@code key} that looks like {@code model} and can be clicked. */
    private static PropLine prop(final String key, final String model) {
        return PropLine.of(key, new PropModel.Model(ResourceLocation.fromNamespaceAndPath("heddle", "heddle_prop/" + model)),
                new Anchor.Face(BlockPos.ZERO, Direction.UP, 0.5F, 0.5F), PropPose.DEFAULT, "")
                .withPick(new PickSpec(new PickShape.Box(new AABB(0, 0, 0, 1, 1, 1)), PickInput.click(PickButton.USE)));
    }

    private SceneService.Shown put(final TargetIdentity at, final PropLine... props) {
        return (SceneService.Shown) scenes.put(ID, new Scene(at, List.of(props), List.of(), List.of(), Optional.empty()));
    }

    private boolean draw(final PropLine p, final MultiBufferSource to) {
        if (!near) return false;
        final String model = ((PropModel.Model) p.model()).id().getPath().substring("heddle_prop/".length());
        pose.pushPose();   // a renderer that throws leaves its own push behind
        (to == frame ? drawn : tried).add(p.key() + "=" + model);
        if (broken.contains(model)) throw new IllegalStateException(model);
        pose.popPose();
        return true;
    }

    /** One frame; what it drew. */
    private List<String> frame() {
        drawn.clear();
        tried.clear();
        final PoseStack.Pose before = pose.last();
        for (final SceneService.Shown s : scenes.live()) s.drawProps(pose, frame, this::draw);
        assertSame(before, pose.last(), "the pose stack is as it was");
        return List.copyOf(drawn);
    }

    @Test
    void aPropThatThrowsIsLeftOutAndEverythingElseIsDrawn() {
        put(ONE, prop("tray", "oak"), prop("tool", "bad"), prop("lamp", "brass"));
        put(TWO, prop("tray", "oak"));
        broken.add("bad");
        assertEquals(List.of("tray=oak", "lamp=brass", "tray=oak"), frame());
        assertEquals(List.of("tray=oak", "lamp=brass", "tray=oak"), frame());
        assertEquals(List.of(), tried, "and it is not tried every frame");
        assertEquals(2, scenes.live().size(), "both benches can still be used");
        assertTrue(scenes.live().get(0).scene.prop("tool").orElseThrow().pick().isPresent(), "the bad thing too, to take it off");
    }

    @Test
    void aBadModelNeverTouchesTheFramesBuffers() {
        put(ONE, prop("tool", "bad"));
        broken.add("bad");
        assertEquals(List.of(), frame());
        assertEquals(List.of("tool=bad"), tried);
        put(TWO, prop("tray", "oak"));
        frame();
        assertEquals(List.of("tray=oak"), tried, "each prop once");
        frame();
        assertEquals(List.of(), tried);
    }

    @Test
    void anEnchantedItemCanBeTried() {
        VertexMultiConsumer.create(AlphaBuffers.NOWHERE.getBuffer(null), AlphaBuffers.NOWHERE.getBuffer(null))
                .addVertex(0, 0, 0).setColor(255, 255, 255, 255).setUv(0, 0).setUv1(0, 0).setUv2(0, 0).setNormal(0, 1, 0);
    }

    @Test
    void anotherModelIsTriedAndTheSameOneIsNot() {
        put(ONE, prop("tool", "bad"));
        broken.add("bad");
        frame();
        put(ONE, prop("tool", "bad"), prop("tray", "oak"));
        assertEquals(List.of("tray=oak"), frame());
        assertEquals(List.of("tray=oak"), tried);
        put(ONE, prop("tool", "iron"));
        assertEquals(List.of("tool=iron"), frame());
        put(ONE, prop("tool", "bad"));
        assertEquals(List.of(), frame());
        assertEquals(List.of("tool=bad"), tried, "it was something else in between");
    }

    @Test
    void anotherGeckoLibModelIsTriedToo() {
        final PropLine plain = prop("tool", "iron");
        put(ONE, plain);
        frame();
        put(ONE, plain.withGeo(new GeoRef(ID, ID, Optional.empty())));
        frame();
        assertEquals(List.of("tool=iron"), tried);
    }

    @Test
    void theModelThatStandsInForAGeckoLibModelIsTriedByItself() {
        final SceneService.Shown s = put(ONE, prop("tool", "iron"));
        final boolean[] geo = {true};
        final SceneService.PropDraw how = new SceneService.PropDraw() {
            @Override
            public boolean draw(final PropLine p, final MultiBufferSource to) {
                (to == frame ? drawn : tried).add(geo[0] ? "geckolib" : "block model");
                if (!geo[0]) throw new IllegalStateException("the block model");
                return true;
            }

            @Override
            public boolean geo(final PropLine p) {
                return geo[0];
            }
        };
        s.drawProps(pose, frame, how);
        assertEquals(List.of("geckolib"), drawn);
        geo[0] = false;
        s.drawProps(pose, frame, how);
        s.drawProps(pose, frame, how);
        assertEquals(List.of("geckolib", "block model"), tried, "each once");
        assertEquals(List.of("geckolib"), drawn, "never into the frame's buffers");
    }

    @Test
    void eachCauseIsLoggedOnce() {
        final List<Boolean> first = new ArrayList<>();
        for (int i = 0; i < 3; i++) first.add(scenes.firstTime("picking", new IllegalStateException("here, " + i)));
        assertEquals(List.of(true, false, false), first, "one place in the code, whatever it says");
        assertTrue(scenes.firstTime("picking", new IllegalStateException("another mod's")), "thrown elsewhere");
        assertTrue(scenes.firstTime("drawing", new IllegalStateException("another part")));
        final IllegalStateException bare = new IllegalStateException();
        bare.setStackTrace(new StackTraceElement[0]);
        assertTrue(scenes.firstTime("picking", bare));
        assertFalse(scenes.firstTime("picking", bare));
    }

    @Test
    void aSceneTakenAwayAndPutAnewStartsAfresh() {
        put(ONE, prop("tool", "bad"));
        broken.add("bad");
        frame();
        scenes.remove(ID, ONE);
        broken.clear();
        put(ONE, prop("tool", "bad"));
        assertEquals(List.of("tool=bad"), frame());
    }

    @Test
    void aPropIsTriedWhenItIsFirstNearEnoughToDraw() {
        put(ONE, prop("tool", "bad"), prop("tray", "oak"));
        broken.add("bad");
        near = false;
        frame();
        near = true;
        assertEquals(List.of("tray=oak"), frame());
        assertEquals(List.of("tool=bad", "tray=oak"), tried);
    }

    @Test
    void aModelThatDrewOnceAndThrowsLaterIsLeftOutFromThen() {
        put(ONE, prop("tool", "iron"), prop("tray", "oak"));
        frame();
        broken.add("iron");
        assertEquals(List.of("tool=iron", "tray=oak"), frame());
        assertEquals(List.of("tray=oak"), frame());
    }

    @Test
    void aRendererThatPushesOnceTooOftenIsDrawnInItsOwnPlace() {
        final SceneService.Shown s = put(ONE, prop("tool", "iron"), prop("tray", "oak"));
        final List<Float> places = new ArrayList<>();
        s.drawProps(pose, frame, (p, to) -> {
            places.add(pose.last().pose().m30());
            pose.translate(1, 0, 0);
            pose.pushPose();
            return true;
        });
        assertEquals(List.of(0F, 0F, 0F, 0F), places);
    }

    @Test
    void aMissingClassIsAFailureLikeAnother() {
        final SceneService.Shown s = put(ONE, prop("tool", "iron"), prop("tray", "oak"));
        final List<String> done = new ArrayList<>();
        s.drawProps(pose, frame, (p, to) -> {
            if (p.key().equals("tool")) throw new NoClassDefFoundError("another mod's renderer");
            if (to == frame) done.add(p.key());
            return true;
        });
        assertEquals(List.of("tray"), done);
    }

    @Test
    void aSceneThatFailsStopsAtItsOwnTargetUntilItIsRemoved() {
        put(ONE, prop("tray", "oak"));
        final SceneService.Shown two = put(TWO, prop("tray", "oak"));
        scenes.fail(ID, ONE, "picking", new IllegalStateException("one"));
        assertEquals(List.of(two), scenes.live());
        put(ONE, prop("tray", "spruce"));
        assertEquals(List.of(two), scenes.live(), "whatever is put there");
        scenes.remove(ID, ONE);
        assertFalse(put(ONE, prop("tray", "oak")).failed);
        assertEquals(2, scenes.live().size());
        scenes.fail(ID, bench(3), "the listener", new IllegalStateException("nothing is shown there"));
        assertEquals(2, scenes.live().size());
    }
}
