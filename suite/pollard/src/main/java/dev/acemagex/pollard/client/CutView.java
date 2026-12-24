package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.Blend;
import dev.acemagex.heddle.api.Drawing;
import dev.acemagex.heddle.api.Layer;
import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickInput;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.PickShape;
import dev.acemagex.heddle.api.PickVolume;
import dev.acemagex.heddle.api.PropPose;
import dev.acemagex.heddle.api.RibbonPoint;
import dev.acemagex.heddle.api.Scene;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.client.ClientHover;
import dev.acemagex.heddle.api.client.HeddleClientApi;
import dev.acemagex.heddle.api.client.SceneListener;
import dev.acemagex.pollard.item.PollardSounds;
import dev.acemagex.pollard.log.CutPicks;
import dev.acemagex.pollard.log.CutStep;
import dev.acemagex.pollard.log.FelledLog;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Cutting;
import dev.acemagex.pollard.rules.Girth;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A log somebody is cutting up: whoever holds it sees where it may be cut, the place they point at brighter, and everybody
 * near by sees the cuts that are begun. What Stint tells and the log's own wood come in either order, so it is drawn from both
 * on the tick after either changed, and else only while somebody cuts. With no such log about it does nothing.
 */
final class CutView implements StepClient<CutStep.Hold>, SceneListener {

    static final CutView INSTANCE = new CutView();

    private static final String STEM = "stem";
    private static final String LIMB = "limb.";
    private static final String RING = "ring.";
    private static final String KERF = "kerf.";
    private static final int GUIDE = 0x70F2E2B0;
    private static final int MEANT = 0xE0FFF2C0;
    private static final float LINE = 0.04F;
    private static final float OPEN = 0.07F;
    private static final float DARK = 0.85F;
    private static final double CLEAR = 0.05;
    /** How far out along a limb it can be taken hold of. */
    private static final double GRIP = 0.6;
    /** A ring and a cut at each place, and the volumes to pick them by, stay under what a scene holds. */
    private static final int MOST = 60;
    private static final int STEMS = 8;
    private static final int STROKE = 7;
    /** The default pose turns a shape about the middle of a block, so a shape round an entity stands this far off. */
    private static final Vec3 PIVOT = PropPose.DEFAULT.pivot();

    private static final class Work {
        private ClientRecord stint;
        private boolean stale = true;
        private FelledLog log;
        /** The wood it was last drawn from. */
        private Timber drawn;
        /** What is being done to it now, and how far that has got; none when it waits for nothing. */
        private Cuts cuts;
        private Cutting cutting = Cutting.NONE;
        private int meant;
        private long sounded;
    }

    private final Map<TargetIdentity, Work> works = new HashMap<>();

    private CutView() {
    }

    // ---- what Stint and the crosshair tell -------------------------------------------------------------------------------

    @Override
    public void shown(final ClientStepQuery q) {
        final Work work = works.computeIfAbsent(q.record().identity(), log -> new Work());
        work.stint = q.record();
        work.stale = true;
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        works.remove(q.record().identity());
        HeddleClientApi.scenes().remove(CutPicks.SCENE, q.record().identity());
    }

    void clear() {
        works.clear();
        HeddleClientApi.scenes().removeAll(CutPicks.SCENE);
    }

    /** The place that would be cut is brighter than the others. */
    @Override
    public void hover(final ClientHover hover) {
        final Work work = works.get(hover.target());
        if (work == null || work.drawn == null || work.cuts == null) return;
        final int was = work.meant;
        work.meant = hover.sample().flatMap(PickSample::at).filter(Anchor.EntityPoint.class::isInstance)
                .map(at -> work.cuts.meant(work.drawn, ((Anchor.EntityPoint) at).local(), work.meant)).orElse(0);
        if (work.meant == was) return;
        HeddleClientApi.scenes().get(CutPicks.SCENE, hover.target()).ifPresent(scene -> {
            ring(work, was).ifPresent(scene::putDrawing);
            ring(work, work.meant).ifPresent(scene::putDrawing);
        });
    }

    void tick(final ClientLevel level, final Player player) {
        for (final Work work : works.values()) {
            if (work.log == null || work.log.isRemoved() || work.log.level() != level) work.log = log(level, work.stint.identity());
            final Timber timber = work.log == null ? null : work.log.timber().orElse(null);
            if (work.stale || timber != work.drawn) {
                work.stale = false;
                work.drawn = timber;
                draw(work, player);
            } else if (timber != null && work.cutting.goes()) {
                goesOn(level, work);
            }
        }
    }

    private static FelledLog log(final ClientLevel level, final TargetIdentity identity) {
        if (!(identity.id() instanceof TargetId.OfEntity id)) return null;
        for (final Entity e : level.entitiesForRendering()) if (e instanceof FelledLog log && log.getUUID().equals(id.uuid())) return log;
        return null;
    }

    /** While somebody cuts: the cut a little deeper, and its sound. */
    private static void goesOn(final ClientLevel level, final Work work) {
        final long now = level.getGameTime();
        HeddleClientApi.scenes().get(CutPicks.SCENE, work.stint.identity()).ifPresent(scene -> kerf(work, work.cutting.at(), now).ifPresent(scene::putDrawing));
        if (now - work.sounded < STROKE) return;
        work.sounded = now;
        work.cuts.cut(work.drawn, work.cutting.at()).map(cut -> work.log.position().add(work.drawn.lying(cut.at()))).ifPresent(at ->
                level.playLocalSound(at.x, at.y, at.z, PollardSounds.CHOP.get(), SoundSource.BLOCKS, 0.8F, 0.95F + 0.1F * level.random.nextFloat(), false));
    }

    // ---- what is drawn -------------------------------------------------------------------------------------------------

    private static void draw(final Work work, final Player player) {
        final TargetIdentity log = work.stint.identity();
        final Optional<ClientStep> step = work.drawn == null ? Optional.empty() : open(work);
        if (step.isEmpty()) {
            work.cuts = null;
            work.cutting = Cutting.NONE;
            HeddleClientApi.scenes().remove(CutPicks.SCENE, log);
            return;
        }
        work.cutting = step.get().shown().map(Cutting::read).orElse(Cutting.NONE);
        final boolean mine = work.stint.holders().contains(player.getUUID());
        final List<Drawing> lines = new ArrayList<>();
        final List<PickVolume> places = new ArrayList<>();
        if (mine) places.add(volume(work, STEM, new PickShape.Boxes(work.drawn.boxes(STEMS).stream().map(CutView::held).toList())));
        final long now = player.level().getGameTime();
        for (final int place : work.cuts.places(work.drawn)) {
            if (places.size() >= MOST || lines.size() >= MOST) break;
            final Optional<Drawing> kerf = kerf(work, place, now);
            kerf.ifPresent(lines::add);
            if (!mine) continue;
            ring(work, place).ifPresent(lines::add);
            if (work.cuts == Cuts.LIMBS) work.cuts.cut(work.drawn, place).ifPresent(cut -> places.add(volume(work, LIMB + place, new PickShape.Box(grip(work.drawn, cut)))));
        }
        HeddleClientApi.scenes().put(CutPicks.SCENE, Scene.of(log).withDrawings(lines).withPicks(places));
    }

    /** The step that does what is to be done to this log next, if it is open. */
    private static Optional<ClientStep> open(final Work work) {
        work.cuts = Cuts.next(work.drawn).orElse(null);
        if (work.cuts == null) return Optional.empty();
        return work.stint.steps().stream().filter(s -> s.type().equals(CutStep.type(work.cuts)) && s.state() == StepState.PENDING).findFirst();
    }

    private static Optional<Drawing> ring(final Work work, final int place) {
        return work.cuts.cut(work.drawn, place).map(cut -> ribbon(work, RING + place, work.drawn.girth(cut).round(), LINE, place == work.meant ? MEANT : GUIDE, Layer.DECAL, Blend.TINT));
    }

    private static Optional<Drawing> kerf(final Work work, final int place, final long now) {
        final double done = work.cutting.done(place, now);
        if (done <= 0) return Optional.empty();
        return work.cuts.cut(work.drawn, place).map(cut -> ribbon(work, KERF + place, work.drawn.girth(cut).through(done / cut.ticks()), OPEN, Blend.dark(DARK), Layer.RIBBON, Blend.DARKEN));
    }

    private static Drawing ribbon(final Work work, final String key, final List<Girth.Point> points, final float width, final int argb, final Layer layer, final Blend blend) {
        final UUID log = work.log.getUUID();
        return new Drawing.Ribbon(key, points.stream().map(p -> new RibbonPoint(new Anchor.EntityPoint(log, -1, p.at(), Vec3.atLowerCornerOf(p.faces().getNormal())))).toList(),
                width, argb, List.of(), layer, blend);
    }

    private static PickVolume volume(final Work work, final String key, final PickShape shape) {
        return new PickVolume(key, new Anchor.EntityPoint(work.log.getUUID(), -1, Vec3.ZERO, new Vec3(0, 1, 0)), PropPose.DEFAULT, shape, PickInput.hold(PickButton.USE));
    }

    private static AABB held(final AABB box) {
        return box.inflate(CLEAR).move(PIVOT);
    }

    /** The foot of a limb, thick enough to point at. */
    private static AABB grip(final Timber timber, final Timber.Cut cut) {
        final Vec3 foot = timber.lying(cut.at());
        return held(new AABB(foot, foot.relative(timber.lying(cut.grows()), GRIP)).inflate(cut.radius() / 16.0));
    }
}
