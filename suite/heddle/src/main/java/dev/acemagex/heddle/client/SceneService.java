package dev.acemagex.heddle.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.RibbonHandle;
import dev.acemagex.heddle.api.client.SceneHandle;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.api.client.SceneLook;
import dev.acemagex.heddle.api.client.Scenes;
import dev.acemagex.heddle.api.client.TextSize;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.Options;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.locale.Language;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import org.slf4j.Logger;

/**
 * The scenes shown on this client (suite/heddle/docs/scenes-props-and-drawings.md): the registered IDs and their listeners, every shown
 * scene with its client state (a ribbon's appended points and marks, a meter's override, local stamps, and since 0.24.1
 * what of it failed: a prop by itself, or the scene at its one target). Client thread only. Internal.
 */
final class SceneService implements Scenes {

    private static final Logger LOG = LogUtils.getLogger();

    private final Map<ResourceLocation, SceneListener> registered = new LinkedHashMap<>();
    private final Map<Key, Shown> shown = new LinkedHashMap<>();
    /** What has been logged as failed, each cause once a session, never by its target ({@link #firstTime}). */
    private final Set<String> said = new HashSet<>();
    /** 0.13.0: the bodies whose drawing failed, by scene ID, target and key: stopped for the session. */
    private final Set<String> failedBodies = new HashSet<>();

    /** 0.26.1: how often the resources, the fonts among them, were loaded anew. */
    private int reloads;

    /** What every width of the font is read with, besides the words: a kept layout stands while this is the same. */
    record FontBasis(Language language, boolean unicode, boolean japanese, int reloads) { }

    void resourcesReloaded() {
        reloads++;
    }

    FontBasis fontBasis() {
        final Options o = Minecraft.getInstance().options;
        return new FontBasis(Language.getInstance(), o.forceUnicodeFont().get(), o.japaneseGlyphVariants().get(), reloads);
    }

    private static String bodyKey(final Key scene, final String body) {
        return scene.id() + "|" + scene.target() + "|" + body;
    }

    record Key(ResourceLocation id, TargetIdentity target) { }

    void register(final ResourceLocation id, final SceneListener listener) {
        if (registered.containsKey(id)) throw new IllegalStateException("Heddle: scene " + id + " is already registered");
        registered.put(id, Objects.requireNonNull(listener, "listener"));
    }

    Optional<SceneListener> listener(final ResourceLocation id) {
        return Optional.ofNullable(registered.get(id));
    }

    @Override
    public SceneHandle put(final ResourceLocation id, final Scene scene) {
        return put(id, scene, SceneLook.USUAL);
    }

    @Override
    public SceneHandle put(final ResourceLocation id, final Scene scene, final SceneLook look) {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(scene, "scene");
        Objects.requireNonNull(look, "look");
        if (!registered.containsKey(id)) throw new IllegalArgumentException("Heddle: scene " + id + " is not registered (RegisterHeddleClientEvent.scene)");
        if (!(scene.target().id() instanceof TargetId.Zone) && usesZonePoint(scene)) {
            throw new IllegalArgumentException("Heddle: scene " + id + " places a zone point on a target that is not a zone");
        }
        final Key key = new Key(id, scene.target());
        final Shown old = shown.get(key);
        final Shown s = new Shown(id, scene, look);
        // 0.13.0: bodies keep this client's cells when the put holds the same grid at the same version (suite/heddle/docs/scenes-cell-bodies.md)
        for (final Drawing d : scene.drawings()) {
            if (!(d instanceof Drawing.Body b)) continue;
            final BodyState state = BodyState.carry(old == null ? null : old.bodies.remove(b.key()), b);
            // a body whose drawing failed stays stopped for the session, whatever is put (a review of 6c5b7912, finding 2)
            if (failedBodies.contains(bodyKey(key, b.key()))) state.failed = true;
            s.bodies.put(b.key(), state);
        }
        // 0.35.0: a weave keeps what is built of it, and only the rows that differ are built anew
        if (old != null) {
            for (final String k : List.copyOf(old.weaves.keySet())) {
                final Optional<Drawing> d = scene.drawing(k);
                // a stamped one is most likely stamped again right after: what it was goes at the next frame if it is not
                final boolean stamped = d.isEmpty() && old.local.get(k) instanceof Drawing.Weave;
                if (stamped || d.orElse(null) instanceof Drawing.Weave) s.weaves.put(k, old.weaves.remove(k));
                s.handedOn |= stamped;
            }
        }
        if (old != null) {
            for (final BodyState gone : old.bodies.values()) gone.close();
            old.bodies.clear();
            old.closeWeaves();
            old.live = false;
            s.keepFailures(old);
            s.keepTexts(old);
            for (final Drawing d : scene.drawings()) {
                final Optional<Drawing> was = old.scene.drawing(d.key());
                if (was.isPresent() && was.get().equals(d)) {
                    final RibbonState r = old.ribbons.get(d.key());
                    if (r != null) s.ribbons.put(d.key(), r);
                    final Drawing.MeterFill m = old.meters.get(d.key());
                    if (m != null) s.meters.put(d.key(), m);
                }
            }
        }
        shown.put(key, s);
        return s;
    }

    @Override
    public void remove(final ResourceLocation id, final TargetIdentity target) {
        final Shown s = shown.remove(new Key(id, target));
        if (s != null) s.end();
    }

    @Override
    public void removeAll(final ResourceLocation id) {
        shown.entrySet().removeIf(e -> {
            if (!e.getKey().id().equals(id)) return false;
            e.getValue().end();
            return true;
        });
    }

    @Override
    public Optional<SceneHandle> get(final ResourceLocation id, final TargetIdentity target) {
        return Optional.ofNullable(shown.get(new Key(id, target)));
    }

    /** The level changed or the player left: every scene goes. */
    void clear() {
        for (final Shown s : shown.values()) s.end();
        shown.clear();
    }

    /** Every shown body, live, in scenes that have not failed (for the picker and the see-through pass). */
    List<BodyState> bodies() {
        final List<BodyState> out = new ArrayList<>();
        for (final Shown s : live()) for (final BodyState b : s.bodies.values()) if (b.live && !b.failed) out.add(b);
        return out;
    }

    /** The scenes to draw and pick now: those that have not failed. */
    List<Shown> live() {
        final List<Shown> out = new ArrayList<>();
        for (final Shown s : shown.values()) if (!s.failed) out.add(s);
        return out;
    }

    /** The scenes to draw in front of the world now (0.27.0); asked every frame, so nothing is made while there are none. */
    List<Shown> front() {
        List<Shown> out = List.of();
        for (final Shown s : shown.values()) {
            if (s.failed || !s.look.front()) continue;
            if (out.isEmpty()) out = new ArrayList<>();
            out.add(s);
        }
        return out;
    }

    /**
     * A scene's drawing, picking or listener failed: the scene at that target stops until it is removed, whatever is put
     * there meanwhile. Other targets of the same ID go on (0.24.1): one mod may show many mods' scenes under one ID.
     */
    void fail(final ResourceLocation id, final TargetIdentity target, final String what, final RuntimeException e) {
        final Shown s = shown.get(new Key(id, target));
        if (s != null) s.failed = true;
        if (firstTime(id + " " + what, e)) {
            LOG.error("Heddle: {} of scene {} at {} failed; it is not drawn or picked there until it is removed", what, id, target, e);
        }
    }

    /**
     * Whether this is the first failure of its cause this session, so that each is logged once. Where it was thrown counts:
     * two mods that show scenes under one ID may fail in the same call for reasons of their own.
     */
    boolean firstTime(final String what, final Throwable e) {
        final StackTraceElement[] from = e.getStackTrace();   // empty for one the machine has seen very often
        return said.add(what + " " + e.getClass().getName() + (from.length == 0 ? "" : " " + from[0]));
    }

    /** Puts a pose stack back to {@code outside}, whatever a renderer that threw left pushed: the level renderer checks it is empty. */
    static void back(final PoseStack pose, final PoseStack.Pose outside) {
        while (pose.last() != outside && !pose.clear()) pose.popPose();
    }

    /** How a prop is drawn. */
    @FunctionalInterface
    interface PropDraw {
        /** Draws it; false when nothing was drawn (too far off, its anchor gone, its GeckoLib model just failed). */
        boolean draw(PropLine prop, MultiBufferSource to);

        /** Whether its GeckoLib model is drawn now, rather than the model that stands in for it. */
        default boolean geo(final PropLine prop) {
            return false;
        }

        /** Whether it is drawn in this pass at all: a scene in front has props among the blocks too (0.27.0). */
        default boolean takes(final PropLine prop) {
            return true;
        }
    }

    /** What a prop's first drawing came to: which of its two models was drawn, and whether that went well. */
    private record Tried(boolean geo, boolean well) { }

    @Override
    public TextSize size(final Drawing.Text text) {
        return TextDraw.layout(Minecraft.getInstance().font, text).size(text);
    }

    int count() {
        return shown.size();
    }

    private static boolean usesZonePoint(final Scene s) {
        for (final PropLine p : s.props()) if (p.at() instanceof Anchor.ZonePoint) return true;
        for (final PickVolume v : s.picks()) if (v.at() instanceof Anchor.ZonePoint) return true;
        for (final Drawing d : s.drawings()) {
            switch (d) {
                case Drawing.Decal x -> {
                    if (x.at() instanceof Anchor.ZonePoint) return true;
                }
                case Drawing.Meter x -> {
                    if (x.at() instanceof Anchor.ZonePoint) return true;
                }
                case Drawing.Ribbon x -> {
                    for (final RibbonPoint p : x.points()) if (p.at() instanceof Anchor.ZonePoint) return true;
                }
                case Drawing.Body x -> {
                    if (x.at() instanceof Anchor.ZonePoint) return true;
                }
                case Drawing.Text x -> {
                    if (x.at() instanceof Anchor.ZonePoint) return true;
                }
                case Drawing.Weave x -> {
                    if (x.at() instanceof Anchor.ZonePoint) return true;
                }
            }
        }
        return false;
    }

    /** A ribbon's points and marks as this client holds them, with a count of changes. */
    static final class RibbonState implements RibbonHandle {
        private final List<RibbonPoint> points;
        private List<Drawing.Mark> marks;
        private boolean live = true;

        RibbonState(final Drawing.Ribbon r) {
            points = new ArrayList<>(r.points());
            marks = r.marks();
        }

        @Override
        public void append(final List<RibbonPoint> more) {
            if (!live) return;
            points.addAll(List.copyOf(more));
            while (points.size() > Drawing.Ribbon.MAX_POINTS) points.remove(0);
        }

        @Override
        public void marks(final List<Drawing.Mark> m) {
            if (!live) return;
            if (m.size() > Drawing.Ribbon.MAX_MARKS) throw new IllegalArgumentException("a ribbon has at most " + Drawing.Ribbon.MAX_MARKS + " marks");
            marks = List.copyOf(m);
        }

        @Override
        public List<RibbonPoint> points() {
            return List.copyOf(points);
        }

        List<Drawing.Mark> currentMarks() {
            return marks;
        }
    }

    /** A shown scene and its handle. */
    final class Shown implements SceneHandle {
        final ResourceLocation id;
        final Scene scene;
        /** 0.27.0: how it was asked to be drawn, at this put or since (0.33.0). */
        SceneLook look;
        final Map<String, RibbonState> ribbons = new LinkedHashMap<>();
        final Map<String, Drawing.MeterFill> meters = new LinkedHashMap<>();
        final Map<String, Drawing> local = new LinkedHashMap<>();
        /** 0.13.0: each body's client state, by key. */
        final Map<String, BodyState> bodies = new LinkedHashMap<>();
        /** 0.35.0: what is built of each weave, by key, from its first frame on. */
        final Map<String, WeaveState> weaves = new HashMap<>();
        /** 0.35.0: some of them were stamps of the scene this one replaced. */
        private boolean handedOn;
        boolean live = true;
        /** Its drawing, picking or listener failed: neither drawn nor picked until it is removed. */
        boolean failed;
        /** 0.26.1: the texts as laid out, handed on by a put. */
        KeptLayouts<FormattedCharSequence> texts = new KeptLayouts<>();
        /** 0.24.1: the props drawn at least once, by key: one that threw is left out. */
        private final Map<String, Tried> tried = new HashMap<>();

        Shown(final ResourceLocation id, final Scene scene, final SceneLook look) {
            this.id = id;
            this.scene = scene;
            this.look = look;
        }

        /** What failed in the scene this one replaces: a prop is tried anew once its model is another, or after a put without it. */
        private void keepFailures(final Shown old) {
            failed = old.failed;
            for (final PropLine p : scene.props()) {
                final Tried went = old.tried.get(p.key());
                if (went == null) continue;
                final Optional<PropLine> was = old.scene.prop(p.key());
                if (was.isPresent() && was.get().model().equals(p.model()) && was.get().geo().equals(p.geo())) tried.put(p.key(), went);
            }
        }

        /** The layouts of the texts that this put still has: a scene is put again for every small change. */
        private void keepTexts(final Shown old) {
            texts = old.texts;
            texts.put(key -> scene.drawing(key).isPresent());
        }

        TextLayout<FormattedCharSequence> laid(final Drawing.Text t, final FontBasis basis) {
            return texts.of(t, basis, x -> TextDraw.layout(Minecraft.getInstance().font, x));
        }

        /**
         * Draws every prop, each by itself (0.24.1): one that throws is left out and logged once, and the rest of the scene
         * is drawn and picked as before. A model's first time, it is drawn into nothing: one that throws halfway through a
         * vertex would break the buffer it shares with others, and the game with it when that buffer ends.
         */
        void drawProps(final PoseStack pose, final MultiBufferSource to, final PropDraw draw) {
            for (final PropLine p : scene.props()) if (draw.takes(p)) drawProp(pose, to, draw, p);
        }

        /** Draws one prop as {@link #drawProps} does. */
        void drawProp(final PoseStack pose, final MultiBufferSource to, final PropDraw draw, final PropLine p) {
            final boolean geo = draw.geo(p);
            final Tried last = tried.get(p.key());
            final boolean known = last != null && last.geo == geo;
            if (known && !last.well) return;
            final PoseStack.Pose outside = pose.last();
            pose.pushPose();
            try {
                if (!known) {
                    if (!draw.draw(p, AlphaBuffers.NOWHERE)) return;
                    tried.put(p.key(), new Tried(geo, true));
                    back(pose, outside);   // a renderer may push once too often without throwing
                    pose.pushPose();
                }
                draw.draw(p, to);
            } catch (final RuntimeException | LinkageError e) {
                tried.put(p.key(), new Tried(geo, false));
                if (firstTime(id + " " + p.model().describe(), e)) {
                    LOG.error("Heddle: drawing the prop {} ({}) of scene {} at {} failed; it is left out until its model changes", p.key(), p.model().describe(), id, scene.target(), e);
                }
            } finally {
                back(pose, outside);
            }
        }

        /** A body's drawing failed: it stays stopped for the session, at this put and every later one (logged by the caller, once). */
        void failBody(final String key) {
            failedBodies.add(bodyKey(new Key(id, scene.target()), key));
        }

        /** The scene is no longer shown: its handle and its bodies' handles stop, and their buffers are freed. */
        void end() {
            live = false;
            for (final BodyState b : bodies.values()) b.close();
            bodies.clear();
            closeWeaves();
        }

        /** Before a frame: frees what a put handed on for a stamp that did not come again. */
        void settleWeaves() {
            if (!handedOn) return;
            handedOn = false;
            weaves.entrySet().removeIf(e -> {
                if (drawingNow(e.getKey()).orElse(null) instanceof Drawing.Weave) return false;
                e.getValue().close();
                return true;
            });
        }

        private void closeWeaves() {
            for (final WeaveState w : weaves.values()) w.close();
            weaves.clear();
        }

        @Override
        public Optional<dev.acemagex.heddle.api.client.BodyHandle> body(final String key) {
            if (!live) return Optional.empty();
            return Optional.ofNullable(bodies.get(key));
        }

        @Override
        public Scene scene() {
            final List<Drawing> all = new ArrayList<>(scene.drawings());
            for (final Drawing d : local.values()) if (scene.drawing(d.key()).isEmpty()) all.add(d);
            if (all.size() > Scene.MAX_DRAWINGS) return scene;
            try {
                return scene.withDrawings(all);
            } catch (final IllegalArgumentException e) {
                return scene;   // the stamps would pass a cap: the scene as put
            }
        }

        @Override
        public boolean shown() {
            return live;
        }

        @Override
        public void look(final SceneLook l) {
            Objects.requireNonNull(l, "look");
            if (live) look = l;
        }

        @Override
        public Optional<RibbonHandle> ribbon(final String key) {
            if (!live) return Optional.empty();
            return drawingNow(key).filter(d -> d instanceof Drawing.Ribbon).map(d -> state((Drawing.Ribbon) d));
        }

        @Override
        public void meterFill(final String key, final Drawing.MeterFill fill) {
            if (live && drawingNow(key).filter(d -> d instanceof Drawing.Meter).isPresent()) meters.put(key, Objects.requireNonNull(fill, "fill"));
        }

        @Override
        public void putDrawing(final Drawing drawing) {
            if (!live) return;
            if (drawing instanceof Drawing.Body) throw new IllegalArgumentException("a body comes with the scene; it is not stamped (0.13.0)");
            if (scene.drawing(drawing.key()).isPresent()) throw new IllegalArgumentException("the scene already has a drawing " + drawing.key());
            if (!drawing.equals(local.remove(drawing.key()))) {   // another one: what was done to the old goes with it, as at a put
                ribbons.remove(drawing.key());
                meters.remove(drawing.key());
            }
            if (scene.drawings().size() + local.size() >= Scene.MAX_DRAWINGS) throw new IllegalArgumentException("the scene is full of drawings");
            local.put(drawing.key(), drawing);
            texts.readAgain(drawing.key());
        }

        @Override
        public void removeDrawing(final String key) {
            if (!live) return;
            local.remove(key);
            final WeaveState weave = scene.drawing(key).isEmpty() ? weaves.remove(key) : null;
            if (weave != null) weave.close();
            texts.forget(key);
            ribbons.remove(key);
            meters.remove(key);
        }

        Optional<Drawing> drawingNow(final String key) {
            final Optional<Drawing> d = scene.drawing(key);
            return d.isPresent() ? d : Optional.ofNullable(local.get(key));
        }

        RibbonState state(final Drawing.Ribbon r) {
            return ribbons.computeIfAbsent(r.key(), k -> new RibbonState(r));
        }

        /** The drawings to draw now: the scene's and the stamps, each ribbon with this client's points and marks. */
        List<Drawing> drawingsNow() {
            final List<Drawing> out = new ArrayList<>(scene.drawings().size() + local.size());
            for (final Drawing d : scene.drawings()) out.add(d);
            for (final Drawing d : local.values()) out.add(d);
            return out;
        }
    }
}
