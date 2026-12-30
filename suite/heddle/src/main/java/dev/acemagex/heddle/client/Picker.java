package dev.acemagex.heddle.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.AnchorFrame;
import dev.acemagex.heddle.api.AnchorFrames;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickMode;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropLine;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.Reach;
import dev.acemagex.heddle.api.ShapeHit;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.ClientPick;
import dev.acemagex.heddle.api.client.HoverPhase;
import dev.acemagex.heddle.api.SmallBodies;
import dev.acemagex.heddle.api.client.Picks;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.heddle.scene.ScenePayloads;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.slf4j.Logger;

/**
 * Heddle's own picker (H5; suite/heddle/docs/scenes-picking-and-effects.md): the crosshair's ray against every shown pick volume, the
 * world's blocks along it and the game's entity hit; the hover, its outline and its listener; the game's attack and
 * use consumed on a fresh press; strokes of press, samples, release or cancel, sent as {@code heddle:pick} and heard by
 * the scene's listener. Client thread only. Internal.
 */
final class Picker implements Picks {

    private static final Logger LOG = LogUtils.getLogger();
    /** A volume's hit wins when it is no farther than the block or entity behind, plus this. */
    private static final double TIE = 1e-3;
    /** A held stroke's samples: one kept at most this often, sent at most this often, in reports of at most 16. */
    private static final long SAMPLE_NANOS = 50_000_000L;
    private static final long SEND_NANOS = 100_000_000L;

    private final SceneService scenes;
    private final ClientEntities entities;
    private final TimedClient timed;

    /** What the crosshair holds, worked out at the last pick: the nearest volume, whatever it answers to. */
    private Target hovered;
    /** 0.18.2: the nearest volume that takes each button, which a press goes to (a spike that takes only attack leaves use to the web under it). */
    private final Target[] pressable = new Target[PickButton.values().length];
    /** The last hover told to a listener, to tell enter, move and leave apart. */
    private Target told;
    /** A press on the attack and use keys not yet matched with its first event. */
    private final boolean[] fresh = new boolean[2];
    /** A key whose press a volume took, still down: its repeats are the volume's. */
    private final boolean[] taken = new boolean[2];
    /** The held stroke, if any. */
    private Stroke stroke;
    private int strokes;
    private boolean outlineFailed;

    Picker(final SceneService scenes, final ClientEntities entities, final TimedClient timed) {
        this.scenes = scenes;
        this.entities = entities;
        this.timed = timed;
    }

    /**
     * One volume under the crosshair: where it is, what it is, and where it was hit. {@code entity} is, for a volume on an
     * entity, that entity's frame at the partial tick the hit was found at (0.25.0): the point is told in it later without
     * looking the entity up, which finds nothing while another level is drawn, and would be a moving entity's next place.
     */
    record Target(SceneService.Shown scene, String key, PickInput input, Anchor anchor, AnchorFrame.Frame posed, float scale, Vec3 pivot, PickShape shape,
                  ShapeHit hit, Vec3 world, Vec3 worldNormal, double distance, AnchorFrame.Frame entity, BodyState body) {
        /** 0.13.0: the same hit, on a body. */
        Target withBody(final BodyState b) {
            return new Target(scene, key, input, anchor, posed, scale, pivot, shape, hit, world, worldNormal, distance, entity, b);
        }

        /** The same volume: by scene ID, target and key, so a scene put again (a new Shown) is not a leave and an enter. */
        boolean same(final Target o) {
            return o != null && o.scene.id.equals(scene.id) && o.scene.scene.target().equals(scene.scene.target()) && o.key.equals(key);
        }
    }

    /** A held stroke on one volume. */
    private final class Stroke {
        final int number;
        final PickButton button;
        final ResourceLocation scene;
        final TargetIdentity target;
        final String volume;
        final long pressNanos;
        final List<PickSample> pending = new ArrayList<>();
        final List<Vec3> pendingLocal = new ArrayList<>();
        /** 0.13.0: whether the pressed volume is a grid of cells (a body or a cells volume): only then are chips taken. */
        final boolean grid;
        /** 0.13.0: chips the client's step half decided, waiting for the next kept sample. */
        final List<dev.acemagex.heddle.api.CellChip> chips = new ArrayList<>();
        /**
         * 0.13.0: the hit the first waiting chip was decided on, before that chip's prediction took its cells away: the
         * samples carrying the chips report it, so the server measures a chip from the hit it was decided on (a review of
         * a0034e58, finding 2); null while no chip waits or the crosshair was off the stroke's volume.
         */
        PickSample chipHit;
        /** 0.13.0: that hit's point in the stroke's volume's frame, paired with it in ClientPick's locals. */
        Vec3 chipHitLocal;
        PickSample last;
        Vec3 lastLocal;
        long lastKept;
        long lastSent;

        Stroke(final int number, final PickButton button, final Target t, final PickSample first, final long now) {
            this.number = number;
            this.button = button;
            this.scene = t.scene.id;
            this.target = t.scene.scene.target();
            this.volume = t.key;
            this.pressNanos = now;
            this.last = first;
            this.lastLocal = t.hit.point();
            this.lastKept = now;
            this.lastSent = now;
            this.grid = t.shape instanceof PickShape.Cells;
        }
    }

    @Override
    public Optional<ClientHover> hovered() {
        final Target t = hovered;
        if (t == null) return Optional.empty();
        return Optional.of(new ClientHover(t.scene.id, t.scene.scene.target(), t.key, HoverPhase.MOVE, Optional.of(sample(t, 0)), Optional.of(t.hit.point())));
    }

    @Override
    public boolean chip(final dev.acemagex.heddle.api.CellChip chip) {
        java.util.Objects.requireNonNull(chip, "chip");
        final Stroke s = stroke;
        if (s == null || !s.grid) return false;
        final Target h = pressable[s.button.ordinal()];   // 0.18.2: what a press of the stroke's button goes to, as its own press did
        if (h != null && !(h.key.equals(s.volume) && h.scene.id.equals(s.scene) && h.scene.scene.target().equals(s.target))) return false;
        if (s.chips.isEmpty()) {
            final int millis = (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - s.pressNanos) / 1_000_000L);
            s.chipHit = h == null ? null : sample(h, Math.max(millis, s.last.millis()));
            s.chipHitLocal = h == null ? null : h.hit.point();
        }
        s.chips.add(chip);
        return true;
    }

    /** Whether a volume under the crosshair takes this button now, hovered or behind it (0.11.0: a client's input claim answers SCENE then). */
    boolean takes(final PickButton button) {
        return pressable[button.ordinal()] != null;
    }

    /** Whether a volume under the crosshair takes the use key now (the unused right-click is held back then). */
    boolean takesUse() {
        return takes(PickButton.USE);
    }

    // ---------------------------------------------------------------- the pick

    /** Each frame before anything is drawn, and again at each input. */
    void onRenderStage(final RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_SKY) return;
        final float partial = e.getPartialTick().getGameTimeDeltaPartialTick(false);
        pick(partial);
        sampleStroke(partial);
    }

    /**
     * Whether the level being drawn is not the player's own (0.25.0). Immersive Portals shows another dimension by
     * switching the client's level and drawing that world inside the player's, every stage again: a pick then would test
     * the player's ray in the wrong world, and its answer would be the frame's last. What was found in the player's own
     * level stands meanwhile.
     */
    static boolean elsewhere() {
        final Minecraft mc = Minecraft.getInstance();
        return mc.player != null && mc.level != null && mc.level != mc.player.level();
    }

    void pick(final float partial) {
        if (elsewhere()) return;
        final Minecraft mc = Minecraft.getInstance();
        final LocalPlayer player = mc.player;
        final Nearest<Target> near = new Nearest<>();
        if (player != null && mc.level != null && mc.screen == null && scenes.count() > 0) {
            final ClientFrames frames = new ClientFrames(mc.level, entities, partial);
            final Vec3 eye = player.getEyePosition(partial);
            final Vec3 look = player.getViewVector(partial);
            final double base = player.blockInteractionRange();
            double longest = base;
            final List<SceneService.Shown> live = scenes.live();
            for (final SceneService.Shown s : live) longest = Math.max(longest, reachOf(s, eye, base));
            final Vec3 end = eye.add(look.scale(longest));
            // the blocks along the ray, as the game's own pick tests them, and the game's entity hit within its range
            final BlockHitResult block = mc.level.clip(SmallBodies.look(eye, end, ClipContext.Fluid.NONE, player));
            final double blockDist = block.getType() == HitResult.Type.MISS ? Double.MAX_VALUE : block.getLocation().distanceTo(eye);
            final Entity entityHit = mc.hitResult instanceof EntityHitResult eh ? eh.getEntity() : null;
            final double entityDist = entityHit == null ? Double.MAX_VALUE : mc.hitResult.getLocation().distanceTo(eye);
            for (final SceneService.Shown s : live) {
                if (!frames.inLevel(s.scene.target())) continue;
                final double reach = reachOf(s, eye, base);
                try {
                    for (final PropLine p : s.scene.props()) {
                        if (p.pick().isEmpty()) continue;
                        final PropPose.Between at = p.move().map(m -> m.at(p.pose(), frames.now())).orElse(PropPose.Between.of(p.pose()));
                        final Target t = test(frames, s, p.key(), p.at(), at, p.pick().get().shape(), p.pick().get().input(), eye, end, reach,
                                blockDist, ignoring(entityHit, p.at(), p.entity().map(b -> b.uuid()).orElse(null)) ? Double.MAX_VALUE : entityDist);
                        if (t != null) near.offer(t, t.distance, t.input);
                    }
                    for (final PickVolume v : s.scene.picks()) {
                        final Target t = test(frames, s, v.key(), v.at(), PropPose.Between.of(v.pose()), v.shape(), v.input(), eye, end, reach,
                                blockDist, ignoring(entityHit, v.at(), null) ? Double.MAX_VALUE : entityDist);
                        if (t != null) near.offer(t, t.distance, t.input);
                    }
                    // 0.13.0: a pickable body, its shape the cells as drawn (predicted chips already gone)
                    for (final BodyState b : s.bodies.values()) {
                        if (!b.live || b.failed || b.body.pick().isEmpty()) continue;
                        final Target t = test(frames, s, b.body.key(), b.body.at(), PropPose.Between.of(b.body.pose()), b.pickShape(), b.body.pick().get(), eye, end,
                                reach, blockDist, ignoring(entityHit, b.body.at(), null) ? Double.MAX_VALUE : entityDist);
                        if (t != null) near.offer(t.withBody(b), t.distance, t.input);
                    }
                } catch (final RuntimeException ex) {
                    scenes.fail(s.id, s.scene.target(), "picking", ex);
                }
            }
        }
        final Target best = near.any();
        hovered = best;
        for (final PickButton b : PickButton.values()) pressable[b.ordinal()] = near.taking(b);
        aim(best);
        tellHover(best);
    }

    /** 0.18.2: the nearest of what is offered, over all and for each button it takes; the first offered wins a tie. */
    static final class Nearest<T> {
        private T any;
        private double anyAt = Double.MAX_VALUE;
        private final List<T> taking = new ArrayList<>(java.util.Collections.nCopies(PickButton.values().length, null));
        private final double[] takingAt = new double[PickButton.values().length];

        void offer(final T t, final double distance, final PickInput input) {
            if (any == null || distance < anyAt) {
                any = t;
                anyAt = distance;
            }
            for (final PickButton b : PickButton.values()) {
                final int i = b.ordinal();
                if (!input.takes(b) || (taking.get(i) != null && distance >= takingAt[i])) continue;
                taking.set(i, t);
                takingAt[i] = distance;
            }
        }

        T any() {
            return any;
        }

        T taking(final PickButton b) {
            return taking.get(b.ordinal());
        }
    }

    /**
     * 0.13.0: each body's aim, in its grid's terms: the cell, its entry face in the grid's frame and the point in cells, of
     * the hovered body and (0.18.2) of one a press of some button goes to; null for the rest.
     */
    private void aim(final Target best) {
        for (final BodyState b : scenes.bodies()) b.aim = null;
        aimAt(best);
        for (final Target t : pressable) aimAt(t);
    }

    private static void aimAt(final Target t) {
        if (t == null || t.body == null) return;
        final int res = t.body.cells.grid().resolution();
        t.body.aim = new dev.acemagex.heddle.api.client.CellAim(t.hit.part(), t.hit.face(), t.hit.point().scale(res));
    }

    private static double reachOf(final SceneService.Shown s, final Vec3 eye, final double base) {
        final Optional<Reach> r = s.scene.reach();
        return r.isPresent() && r.get().within().contains(eye) ? Math.max(base, r.get().blocks()) : base;
    }

    /** Whether the game's entity hit is a volume's own entity (its anchor's, or its line's backing entity), which it must not lose to. */
    private static boolean ignoring(final Entity hit, final Anchor at, final UUID backing) {
        if (hit == null) return false;
        if (at instanceof Anchor.EntityPoint e && e.uuid().equals(hit.getUUID())) return true;
        return backing != null && backing.equals(hit.getUUID());
    }

    private Target test(final ClientFrames frames, final SceneService.Shown s, final String key, final Anchor at, final PropPose.Between pose,
                        final PickShape shape, final PickInput input, final Vec3 eye, final Vec3 end, final double reach, final double blockDist,
                        final double entityDist) {
        final Optional<AnchorFrame.Frame> anchor = frames.frame(s.scene.target(), at);
        if (anchor.isEmpty()) return null;
        // 0.16.0: a set of faces is world blocks, so its frame is the world: the anchor ties it to its scene, the pose places
        // nothing, and the ray is tested in world doubles (a frame's round trip goes through floats, which would move the
        // point at large coordinates: a review of 1583f4bb, finding 1)
        if (shape instanceof PickShape.Faces faces) {
            final Optional<ShapeHit> hit = aimFaces(faces, eye, end);
            if (hit.isEmpty()) return null;
            final Vec3 world = hit.get().point();
            final double d = world.distanceTo(eye);
            if (d > reach || d > Math.min(blockDist, entityDist) + TIE) return null;
            final Direction f = hit.get().face();
            return new Target(s, key, input, at, WORLD, 1F, Vec3.ZERO, shape, hit.get(), world, new Vec3(f.getStepX(), f.getStepY(), f.getStepZ()), d,
                    null, null);
        }
        final AnchorFrame.Frame posed = AnchorFrames.posed(anchor.get(), pose.offset(), pose.rotation());
        final Vec3 from = AnchorFrames.worldToModel(posed, pose.scale(), pose.pivot(), eye);
        final Vec3 to = AnchorFrames.worldToModel(posed, pose.scale(), pose.pivot(), end);
        final Optional<ShapeHit> hit = shape.clip(from, to);
        if (hit.isEmpty()) return null;
        final Vec3 world = AnchorFrames.modelToWorld(posed, pose.scale(), pose.pivot(), hit.get().point());
        final double d = world.distanceTo(eye);
        if (d > reach || d > Math.min(blockDist, entityDist) + TIE) return null;
        final Direction f = hit.get().face();
        final Vec3 normal = AnchorFrames.directionToWorld(posed, new Vec3(f.getStepX(), f.getStepY(), f.getStepZ()));
        final AnchorFrame.Frame entity = at instanceof Anchor.EntityPoint e ? frames.entityFrame(e.uuid(), e.part()).orElse(null) : null;
        return new Target(s, key, input, at, posed, pose.scale(), pose.pivot(), shape, hit.get(), world, normal, d, entity, null);
    }

    /** The world as a frame: no turn, at the origin (a {@link PickShape.Faces} volume's frame, 0.16.0). */
    static final AnchorFrame.Frame WORLD = new AnchorFrame.Frame(Vec3.ZERO, new org.joml.Quaternionf());

    /**
     * The hit as a sample: an anchor of the volume's anchor type, the box face turned into the world, its part. On a
     * {@link PickShape.Faces} volume (0.16.0) the anchor is the face actually hit, exact on that face (B-184's one
     * requirement), not the volume's own anchor.
     */
    static PickSample sample(final Target t, final int millis) {
        if (t.shape instanceof PickShape.Faces faces) {
            final dev.acemagex.heddle.api.BlockFace hitFace = faces.faces().get(t.hit.part());
            final Anchor at = facesSampleAnchor(faces, t.hit);
            if (!PickSample.fits(at)) return PickSample.miss(millis);
            return PickSample.hit(at, hitFace.face(), t.hit.part(), millis);
        }
        if (t.anchor instanceof Anchor.EntityPoint && t.entity == null) return PickSample.miss(millis);
        final Anchor at = AnchorFrames.toAnchor(t.anchor, ClientFrames.zoneCorner(t.scene.scene.target()).orElse(null), t.entity, t.world, t.worldNormal);
        if (!PickSample.fits(at)) return PickSample.miss(millis);   // outside what a report carries: sent as off the volume
        final Direction face = Direction.getNearest(t.worldNormal.x, t.worldNormal.y, t.worldNormal.z);
        return PickSample.hit(at, face, t.hit.part(), millis);
    }

    private void tellHover(final Target now) {
        final Target was = told;
        told = now;
        if (was != null && !was.same(now)) listen(was.scene, l -> l.hover(new ClientHover(was.scene.id, was.scene.scene.target(), was.key, HoverPhase.LEAVE,
                Optional.empty(), Optional.empty())));
        if (now == null) return;
        if (was == null || !was.same(now)) {
            listen(now.scene, l -> l.hover(new ClientHover(now.scene.id, now.scene.scene.target(), now.key, HoverPhase.ENTER, Optional.of(sample(now, 0)),
                    Optional.of(now.hit.point()))));
        } else if (was.world.distanceToSqr(now.world) > 1e-8) {
            listen(now.scene, l -> l.hover(new ClientHover(now.scene.id, now.scene.scene.target(), now.key, HoverPhase.MOVE, Optional.of(sample(now, 0)),
                    Optional.of(now.hit.point()))));
        }
    }

    private void listen(final SceneService.Shown s, final Consumer<SceneListener> call) {
        listen(s.id, s.scene.target(), call);
    }

    /** Tells the ID's listener; if it throws, the scene at {@code target} stops. */
    private void listen(final ResourceLocation id, final TargetIdentity target, final Consumer<SceneListener> call) {
        final Optional<SceneListener> l = scenes.listener(id);
        if (l.isEmpty()) return;
        try {
            call.accept(l.get());
        } catch (final RuntimeException e) {
            scenes.fail(id, target, "the listener", e);
        }
    }

    // ---------------------------------------------------------------- input

    void onMouse(final InputEvent.MouseButton.Pre e) {
        final Minecraft mc = Minecraft.getInstance();
        if (e.getAction() != InputConstants.PRESS || mc.screen != null) return;
        if (mc.options.keyAttack.matchesMouse(e.getButton())) down(PickButton.ATTACK);
        if (mc.options.keyUse.matchesMouse(e.getButton())) down(PickButton.USE);
    }

    void onKey(final InputEvent.Key e) {
        final Minecraft mc = Minecraft.getInstance();
        if (e.getAction() != InputConstants.PRESS || mc.screen != null) return;
        if (mc.options.keyAttack.matches(e.getKey(), e.getScanCode())) down(PickButton.ATTACK);
        if (mc.options.keyUse.matches(e.getKey(), e.getScanCode())) down(PickButton.USE);
    }

    /** What an event of a key is to the picker: a press, a repeat of the press a volume took, or none of a volume's. */
    enum Press { NEW, REPEAT, OTHER }

    /**
     * Tells them apart. {@code fresh}: the key went down since its last event; {@code held}: a volume took its last press, and no
     * tick has seen the key up since. A key that came up and went down again between two ticks is both, and is a press.
     */
    static Press press(final boolean fresh, final boolean held) {
        if (fresh) return Press.NEW;
        return held ? Press.REPEAT : Press.OTHER;
    }

    /** What this event of a button's key is. A press that finds the last one still held ends it first: the key came up in between, and no tick saw it. */
    Press event(final PickButton button) {
        final int b = button.ordinal();
        final boolean held = taken[b] || (stroke != null && stroke.button == button);
        final Press press = press(fresh[b], held);
        fresh[b] = false;
        if (press == Press.NEW && held) up(button);
        return press;
    }

    /** A button's key went down. */
    void down(final PickButton button) {
        fresh[button.ordinal()] = true;
    }

    /** {@code InteractionKeyMappingTriggered}, at {@code HIGH}: a fresh press goes to the nearest volume under the crosshair taking that button; its repeats too. */
    void onInteraction(final InputEvent.InteractionKeyMappingTriggered e) {
        final PickButton button = e.isAttack() ? PickButton.ATTACK : e.isUseItem() ? PickButton.USE : null;
        if (button == null) return;
        final Press press = event(button);
        final Minecraft mc = Minecraft.getInstance();
        if (press == Press.REPEAT) {
            cancelRepeat(e, mc);   // a repeat of a press a volume took: the volume's, wherever the crosshair is
            return;
        }
        if (press == Press.OTHER) return;
        pick(1F);   // the tick re-picked the game's hit just before the key bindings; so do we
        final Target t = pressable[button.ordinal()];
        if (t == null) return;
        if (button == PickButton.ATTACK && mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK && timed.claims(bh)) return;   // the beat first
        press(t, button, () -> {
            e.setCanceled(true);
            e.setSwingHand(button == PickButton.ATTACK);
            if (button == PickButton.ATTACK && mc.gameMode != null && mc.gameMode.isDestroying()) mc.gameMode.stopDestroyBlock();
        });
    }

    /** A fresh press a volume took: {@code take} keeps it from the game, the key is the volume's own until it comes up, and a hold volume's stroke begins. */
    void press(final Target t, final PickButton button, final Runnable take) {
        final long now = System.nanoTime();
        final PickSample first = sample(t, 0);
        if (first.at().isEmpty()) return;   // no report can carry its point, and the server takes no press without one (0.26.3): the click stays the game's
        take.run();
        taken[button.ordinal()] = true;
        final int number = ++strokes;
        if (t.input.mode() == PickMode.HOLD) {
            endStroke(PickPhase.CANCEL);   // one held with the other button, if any: two are never open at once
            stroke = new Stroke(number, button, t, first, now);
        }
        final PickPhase phase = t.input.mode() == PickMode.HOLD ? PickPhase.PRESS : PickPhase.CLICK;   // a click opens no stroke
        send(t.scene.id, t.scene.scene.target(), t.key, button, phase, number, List.of(first), List.of(t.hit.point()));
    }

    private static void cancelRepeat(final InputEvent.InteractionKeyMappingTriggered e, final Minecraft mc) {
        e.setCanceled(true);
        e.setSwingHand(false);
        if (e.isAttack() && mc.gameMode != null && mc.gameMode.isDestroying()) mc.gameMode.stopDestroyBlock();
    }

    /** Each client tick: a screen that opened cancels a held stroke; a key that came up ends what it took (a held stroke releases). */
    void onTick() {
        final Minecraft mc = Minecraft.getInstance();
        onTick(mc.screen != null, mc.options.keyAttack.isDown(), mc.options.keyUse.isDown());
    }

    void onTick(final boolean screen, final boolean attackDown, final boolean useDown) {
        if (screen) endStroke(PickPhase.CANCEL);   // for a screen laid with no event, such as a mod's GUI layer
        keys(attackDown, useDown);
    }

    /**
     * A screen is opening (0.26.1). The keys are still as the player has them, and the game lifts every one right after,
     * which is no release: one let go since the last tick releases, what is still held is cancelled.
     */
    void onScreen() {
        final Minecraft mc = Minecraft.getInstance();
        onScreen(mc.options.keyAttack.isDown(), mc.options.keyUse.isDown());
    }

    void onScreen(final boolean attackDown, final boolean useDown) {
        keys(attackDown, useDown);
        endStroke(PickPhase.CANCEL);
    }

    private void keys(final boolean attackDown, final boolean useDown) {
        if (taken[0] && !attackDown) up(PickButton.ATTACK);
        if (taken[1] && !useDown) up(PickButton.USE);
    }

    private void up(final PickButton button) {
        taken[button.ordinal()] = false;
        if (stroke != null && stroke.button == button) endStroke(PickPhase.RELEASE);
    }

    /**
     * While a held stroke runs, each frame: a sample against its own volume, or when the ray misses it, against the
     * scene's other volumes that take the same button as a hold (a trace crossing from one block face onto the next);
     * the stroke keeps its own volume's key, and each sample's anchor says where it landed.
     */
    private void sampleStroke(final float partial) {
        final Stroke s = stroke;
        if (s == null || elsewhere()) return;
        final Minecraft mc = Minecraft.getInstance();
        final Optional<SceneService.Shown> scene = scenes.live().stream().filter(x -> x.id.equals(s.scene) && x.scene.target().equals(s.target)).findFirst();
        final Optional<VolumeRef> volume = scene.flatMap(x -> volume(x, s.volume));
        if (volume.isEmpty() || mc.player == null || mc.level == null) {
            endStroke(PickPhase.CANCEL);
            return;
        }
        final long now = System.nanoTime();
        if (now - s.lastKept >= SAMPLE_NANOS || !s.chips.isEmpty()) {
            s.lastKept = now;
            final ClientFrames frames = new ClientFrames(mc.level, entities, partial);
            final Vec3 eye = mc.player.getEyePosition(partial);
            final double reach = reachOf(scene.get(), eye, mc.player.blockInteractionRange());
            final Vec3 end = eye.add(mc.player.getViewVector(partial).scale(reach));
            final VolumeRef v = volume.get();
            // 0.16.0: a held stroke on a set of faces still stops at a nearer solid block, as hover and the press do, so it
            // never samples a face behind rock (the author's 110 A; a review of 1583f4bb, finding 3), whether the stroke's
            // own volume or another it moves onto is the set of faces (a review of de414a4e, finding 1); other shapes keep
            // the stroke through anything, as they always have
            double heldBlockDist = Double.MAX_VALUE;
            if (facesIn(scene.get())) {
                final BlockHitResult block = mc.level.clip(SmallBodies.look(eye, end, ClipContext.Fluid.NONE, mc.player));
                if (block.getType() != HitResult.Type.MISS) heldBlockDist = block.getLocation().distanceTo(eye);
            }
            Target t = test(frames, scene.get(), s.volume, v.at, v.pose, v.shape, v.input, eye, end, reach, heldBlockFor(v.shape, heldBlockDist), Double.MAX_VALUE);
            if (t == null) t = nearestOther(frames, scene.get(), s, eye, end, reach, heldBlockDist);
            final int millis = (int) Math.min(Integer.MAX_VALUE, (now - s.pressNanos) / 1_000_000L);
            final PickSample p = t == null ? PickSample.miss(millis) : sample(t, millis);
            if (t != null) s.lastLocal = t.key.equals(s.volume) ? t.hit.point() : inPressedFrame(frames, scene.get(), v, t.world).orElse(s.lastLocal);
            if (s.chips.isEmpty()) {
                s.last = p;
                s.pending.add(p);
                s.pendingLocal.add(s.lastLocal);
            } else {
                takeChips(s, p);
            }
        }
        if (!s.pending.isEmpty() && (now - s.lastSent >= SEND_NANOS || s.pending.size() >= PickReport.MAX_SAMPLES)) flush(s, now);
    }

    /** A face anchor exact on the face hit: the world point (where the ray crossed the face's plane) laid on the face's square. */
    static Anchor.Face facesAnchor(final dev.acemagex.heddle.api.BlockFace face, final Vec3 world) {
        return AnchorFrames.faceAnchor(face.pos(), face.face(), world);
    }

    /** The picker's test of a {@link PickShape.Faces} volume: the eye's ray against its slabs, in world doubles (0.16.0). */
    static Optional<ShapeHit> aimFaces(final PickShape.Faces faces, final Vec3 eye, final Vec3 end) {
        return faces.clip(eye, end);
    }

    /** The sample's anchor the picker reports for a faces hit: the face hit, exact at the point found (plain tests call it). */
    static Anchor.Face facesSampleAnchor(final PickShape.Faces faces, final ShapeHit hit) {
        return facesAnchor(faces.faces().get(hit.part()), hit.point());
    }

    /** A world point in the pressed volume's own frame (its model units), so every local point of a stroke is in one frame. */
    private static Optional<Vec3> inPressedFrame(final ClientFrames frames, final SceneService.Shown scene, final VolumeRef v, final Vec3 world) {
        if (v.shape instanceof PickShape.Faces) return Optional.of(world);   // 0.16.0: its frame is the world
        return frames.frame(scene.scene.target(), v.at).map(a -> AnchorFrames.worldToModel(
                AnchorFrames.posed(a, v.pose.offset(), v.pose.rotation()), v.pose.scale(), v.pose.pivot(), world));
    }

    /**
     * The nearest hit among the scene's other hold volumes that take the stroke's button; a set of faces among them stops
     * at the nearer solid block {@code heldBlockDist} (0.16.0), any other shape takes the stroke through anything.
     */
    private Target nearestOther(final ClientFrames frames, final SceneService.Shown scene, final Stroke s, final Vec3 eye, final Vec3 end, final double reach,
                                final double heldBlockDist) {
        if (s.grid) return null;   // 0.13.0: a chip always belongs to the stroke's own grid (the analyst's check, 8 d)
        final double now = frames.now();
        Target best = null;
        for (final PickVolume v : scene.scene.picks()) {
            if (v.key().equals(s.volume) || v.input().mode() != PickMode.HOLD || !v.input().takes(s.button) || v.shape() instanceof PickShape.Cells) continue;
            final Target t = test(frames, scene, v.key(), v.at(), PropPose.Between.of(v.pose()), v.shape(), v.input(), eye, end, reach,
                    heldBlockFor(v.shape(), heldBlockDist), Double.MAX_VALUE);
            if (t != null && (best == null || t.distance < best.distance)) best = t;
        }
        for (final PropLine p : scene.scene.props()) {
            if (p.key().equals(s.volume) || p.pick().isEmpty() || p.pick().get().input().mode() != PickMode.HOLD || !p.pick().get().input().takes(s.button)
                    || p.pick().get().shape() instanceof PickShape.Cells) continue;
            final PropPose.Between at = p.move().map(m -> m.at(p.pose(), now)).orElse(PropPose.Between.of(p.pose()));
            final Target t = test(frames, scene, p.key(), p.at(), at, p.pick().get().shape(), p.pick().get().input(), eye, end, reach,
                    heldBlockFor(p.pick().get().shape(), heldBlockDist), Double.MAX_VALUE);
            if (t != null && (best == null || t.distance < best.distance)) best = t;
        }
        return best;
    }

    /** The block distance a held stroke's test uses for a shape: the nearer solid block for a set of faces, none for the rest. */
    static double heldBlockFor(final PickShape shape, final double heldBlockDist) {
        return shape instanceof PickShape.Faces ? heldBlockDist : Double.MAX_VALUE;
    }

    /** Whether a scene holds a set of faces among its volumes or props' picks (then a held stroke clips the blocks once a sample). */
    private static boolean facesIn(final SceneService.Shown scene) {
        for (final PickVolume v : scene.scene.picks()) if (v.shape() instanceof PickShape.Faces) return true;
        for (final PropLine p : scene.scene.props()) if (p.pick().isPresent() && p.pick().get().shape() instanceof PickShape.Faces) return true;
        return false;
    }

    private void flush(final Stroke s, final long now) {
        s.lastSent = now;
        final List<PickSample> out = List.copyOf(s.pending);
        final List<Vec3> locals = List.copyOf(s.pendingLocal);
        s.pending.clear();
        s.pendingLocal.clear();
        send(s.scene, s.target, s.volume, s.button, PickPhase.SAMPLES, s.number, out, locals);
    }

    /**
     * 0.13.0: every waiting chip into samples now, at most {@code MAX_CHIPS} each, reporting the hit the first was decided
     * on (or, when there is none, {@code otherwise}); several samples in one frame when more than 32 wait, so no chip waits
     * past the frame after it was taken.
     */
    private void takeChips(final Stroke s, final PickSample otherwise) {
        final PickSample base = s.chipHit != null ? s.chipHit : otherwise;
        final Vec3 local = s.chipHit != null ? s.chipHitLocal : s.lastLocal;
        while (!s.chips.isEmpty()) {
            final int n = Math.min(s.chips.size(), PickSample.MAX_CHIPS);
            final PickSample p = base.withChips(List.copyOf(s.chips.subList(0, n)));
            s.chips.subList(0, n).clear();
            s.last = p;
            s.pending.add(p);
            s.pendingLocal.add(local);
        }
        s.lastLocal = local;   // the last sample and its own point stay a pair, for a release sent before the next kept frame
        s.chipHit = null;
        s.chipHitLocal = null;
    }

    private void endStroke(final PickPhase how) {
        final Stroke s = stroke;
        stroke = null;
        if (s == null) return;
        // 0.13.0: chips still waiting (a quick tap ends the stroke before any frame kept a sample) go before the end (a review of a0034e58, finding 1)
        if (!s.chips.isEmpty()) takeChips(s, s.last);
        if (!s.pending.isEmpty()) flush(s, System.nanoTime());
        final int millis = (int) Math.min(Integer.MAX_VALUE, (System.nanoTime() - s.pressNanos) / 1_000_000L);
        final PickSample last = new PickSample(s.last.at(), s.last.face(), s.last.part(), Math.max(s.last.millis(), millis));   // no chips: a release carries none
        send(s.scene, s.target, s.volume, s.button, how, s.number, List.of(last), List.of(s.lastLocal));
    }

    /** The level changed or the player left: a held stroke is cancelled, every hover forgotten. */
    void clear() {
        if (stroke != null) endStroke(PickPhase.CANCEL);
        hovered = null;
        java.util.Arrays.fill(pressable, null);
        told = null;
        taken[0] = taken[1] = false;
        fresh[0] = fresh[1] = false;
    }

    private record VolumeRef(Anchor at, PropPose.Between pose, PickShape shape, PickInput input) { }

    private static Optional<VolumeRef> volume(final SceneService.Shown s, final String key) {
        final Optional<PickVolume> v = s.scene.pick(key);
        if (v.isPresent()) return Optional.of(new VolumeRef(v.get().at(), PropPose.Between.of(v.get().pose()), v.get().shape(), v.get().input()));
        final BodyState b = s.bodies.get(key);
        if (b != null && b.live && !b.failed && b.body.pick().isPresent()) {
            return Optional.of(new VolumeRef(b.body.at(), PropPose.Between.of(b.body.pose()), b.pickShape(), b.body.pick().get()));
        }
        final Optional<PropLine> p = s.scene.prop(key);
        final double now = Minecraft.getInstance().level == null ? 0 : Minecraft.getInstance().level.getGameTime();
        return p.filter(x -> x.pick().isPresent()).map(x -> new VolumeRef(x.at(), x.move().map(m -> m.at(x.pose(), now)).orElse(PropPose.Between.of(x.pose())),
                x.pick().get().shape(), x.pick().get().input()));
    }

    private final Set<ResourceLocation> sendFailed = new HashSet<>();

    private void send(final ResourceLocation scene, final TargetIdentity target, final String volume, final PickButton button, final PickPhase phase,
                      final int number, final List<PickSample> samples, final List<Vec3> locals) {
        final Minecraft mc = Minecraft.getInstance();
        try {
            if (mc.getConnection() != null && mc.getConnection().hasChannel(ScenePayloads.Pick.TYPE)) {
                PacketDistributor.sendToServer(new ScenePayloads.Pick(new PickReport(scene, target, volume, button, phase, number, samples)));
            }
        } catch (final RuntimeException e) {
            if (sendFailed.add(scene)) LOG.error("Heddle: sending a pick of scene {} failed", scene, e);
        }
        final ClientPick pick = new ClientPick(scene, target, volume, button, phase, number, samples, locals);
        listen(scene, target, l -> l.picked(pick));   // whatever has become of the scene: a stroke that began must be heard to end
    }

    // ---------------------------------------------------------------- the outline

    void onBlockHighlight(final RenderHighlightEvent.Block e) {
        if (hovered != null) e.setCanceled(true);   // the volume took the crosshair: no outline on the block behind
    }

    void drawOutline(final PoseStack pose, final MultiBufferSource buffers, final Vec3 cam) {
        final Target t = hovered;
        if (t == null || outlineFailed || elsewhere()) return;   // not at the same place in another dimension
        final Vec3 o = t.posed.origin().subtract(cam);
        pose.translate(o.x, o.y, o.z);
        pose.mulPose(t.posed.rotation());
        pose.scale(t.scale, t.scale, t.scale);
        pose.translate(-t.pivot.x, -t.pivot.y, -t.pivot.z);
        for (final AABB box : t.shape.outline()) LevelRenderer.renderLineBox(pose, buffers.getBuffer(RenderType.lines()), box, 1.0F, 0.85F, 0.2F, 1.0F);
    }

    void failOutline(final RuntimeException e) {
        if (!outlineFailed) LOG.error("Heddle: drawing the pick outline failed; it is not drawn again this session", e);
        outlineFailed = true;
    }
}
