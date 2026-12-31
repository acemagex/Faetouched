package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.BodyHandle;
import dev.acemagex.heddle.api.client.RibbonHandle;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneLook;
import dev.acemagex.heddle.api.client.Scenes;
import dev.acemagex.heddle.api.client.TextSize;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Heddle's scenes as far as Pollard's views use them, with the rules of {@code SceneService.Shown}: a stamp whose key the
 * scene as put holds is refused, and so is one past what a scene holds; a put drops the stamps; and a stamped ribbon is drawn
 * from what the first frame after its first stamp found, until its key is removed or the scene is put anew.
 */
final class FakeScenes implements Scenes {

    static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath("pollard", "test");
    static final ResourceKey<Level> OVERWORLD = ResourceKey.create(Registries.DIMENSION, ResourceLocation.withDefaultNamespace("overworld"));
    static final TargetIdentity TREE = new TargetIdentity(ResourceLocation.fromNamespaceAndPath("pollard", "tree"), Optional.of(OVERWORLD), new TargetId.AtBlock(BlockPos.ZERO));

    private final Map<TargetIdentity, Shown> shown = new HashMap<>();

    /** A line this many blocks long. */
    static Drawing line(final String key, final double length) {
        return new Drawing.Ribbon(key, List.of(point(0), point(length)), 0.1F, -1, List.of(), Layer.RIBBON);
    }

    private static RibbonPoint point(final double x) {
        return new RibbonPoint(new Anchor.Point(OVERWORLD, new Vec3(x, 0, 0), Optional.empty()));
    }

    static PickVolume pick(final String key) {
        return new PickVolume(key, new Anchor.Face(BlockPos.ZERO, Direction.SOUTH, 0, 0), PropPose.DEFAULT, new PickShape.Box(new AABB(0, 0, 0, 1, 1, 1)), PickInput.hold(PickButton.USE));
    }

    /** The colour a ribbon was last given. */
    int colour(final TargetIdentity at, final String key) {
        final Shown s = shown.get(at);
        return ((Drawing.Ribbon) Optional.ofNullable(s.stamps.get(key)).or(() -> s.scene.drawing(key)).orElseThrow()).argb();
    }

    /** A frame is drawn: this line's points on it. */
    List<RibbonPoint> drawn(final TargetIdentity at, final String key) {
        return shown.get(at).frame().get(key);
    }

    /** A frame is drawn: how long this line is on it. */
    double seen(final TargetIdentity at, final String key) {
        return ((Anchor.Point) drawn(at, key).getLast().at()).pos().x;
    }

    boolean shows(final TargetIdentity at, final String key) {
        return shown.containsKey(at) && shown.get(at).frame().containsKey(key);
    }

    @Override
    public SceneHandle put(final ResourceLocation id, final Scene scene) {
        final Shown s = new Shown(scene);
        shown.put(scene.target(), s);
        return s;
    }

    /** Heddle 0.27: a scene drawn in another way. No view of Pollard's asks for one. */
    @Override
    public SceneHandle put(final ResourceLocation id, final Scene scene, final SceneLook look) {
        throw new UnsupportedOperationException();
    }

    @Override
    public void remove(final ResourceLocation id, final TargetIdentity target) {
        shown.remove(target);
    }

    @Override
    public void removeAll(final ResourceLocation id) {
        shown.clear();
    }

    @Override
    public Optional<SceneHandle> get(final ResourceLocation id, final TargetIdentity target) {
        return Optional.ofNullable(shown.get(target));
    }

    @Override
    public TextSize size(final Drawing.Text text) {
        throw new UnsupportedOperationException();
    }

    private static final class Shown implements SceneHandle {

        private final Scene scene;
        private final Map<String, Drawing> stamps = new LinkedHashMap<>();
        private final Map<String, List<RibbonPoint>> ribbons = new HashMap<>();

        private Shown(final Scene scene) {
            this.scene = scene;
        }

        private Map<String, List<RibbonPoint>> frame() {
            final Map<String, List<RibbonPoint>> out = new HashMap<>();
            for (final Drawing d : scene.drawings()) out.put(d.key(), ribbons.computeIfAbsent(d.key(), k -> ((Drawing.Ribbon) d).points()));
            for (final Drawing d : stamps.values()) out.put(d.key(), ribbons.computeIfAbsent(d.key(), k -> ((Drawing.Ribbon) d).points()));
            return out;
        }

        @Override
        public Scene scene() {
            return scene;
        }

        @Override
        public boolean shown() {
            return true;
        }

        /** Heddle 0.33: no view of Pollard's asks for it. */
        @Override
        public void look(final SceneLook look) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void putDrawing(final Drawing drawing) {
            if (scene.drawing(drawing.key()).isPresent()) throw new IllegalArgumentException("the scene already has a drawing " + drawing.key());
            stamps.remove(drawing.key());
            if (scene.drawings().size() + stamps.size() >= Scene.MAX_DRAWINGS) throw new IllegalArgumentException("the scene is full of drawings");
            stamps.put(drawing.key(), drawing);
        }

        @Override
        public void removeDrawing(final String key) {
            stamps.remove(key);
            ribbons.remove(key);
        }

        @Override
        public Optional<RibbonHandle> ribbon(final String key) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void meterFill(final String key, final Drawing.MeterFill fill) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<BodyHandle> body(final String key) {
            throw new UnsupportedOperationException();
        }
    }
}
