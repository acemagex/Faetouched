package dev.acemagex.pollard.client;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickSample;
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
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.pollard.rules.Tool;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.client.ClientRecord;
import dev.acemagex.stint.api.client.ClientStep;
import dev.acemagex.stint.api.client.ClientStepQuery;
import dev.acemagex.stint.api.client.StepClient;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.entity.PartEntity;

/**
 * A log somebody is cutting up: whoever holds it sees where it may be cut, the place they point at brighter, and everybody
 * near by sees the cuts that are begun. What Stint tells and the log's own wood come in either order, so it is drawn from both
 * on the tick after either changed, and else only while somebody cuts. With no such log about it does nothing.
 */
final class CutView implements StepClient<CutStep.Hold>, SceneListener {

    static final CutView INSTANCE = new CutView();

    /** The least ticks between two sounds of a cut. */
    private static final int STROKE = 7;

    private static final class Work {
        private final UUID id;
        private final CutSketch sketch;
        private ClientRecord stint;
        /** What the other hand holds to split its stem. */
        private Optional<Tool> splitter = Optional.empty();
        private boolean stale = true;
        private FelledLog log;
        /** The wood it was last drawn from. */
        private Timber drawn;
        /** Whether this player's other hand held what splits a stem when it was last drawn. */
        private boolean wedge;
        private long sounded;

        private Work(final UUID id, final CutSketch sketch) {
            this.id = id;
            this.sketch = sketch;
        }
    }

    private final Map<TargetIdentity, Work> works = new HashMap<>();
    private final Sketch sketch = new Sketch(HeddleClientApi::scenes, CutPicks.SCENE);

    private CutView() {
    }

    // ---- what Stint and the crosshair tell -------------------------------------------------------------------------------

    @Override
    public void shown(final ClientStepQuery q) {
        final TargetIdentity at = q.record().identity();
        if (!(at.id() instanceof TargetId.OfEntity log)) return;
        final Work work = works.computeIfAbsent(at, k -> new Work(log.uuid(), new CutSketch(sketch, at, log.uuid())));
        work.stint = q.record();
        work.splitter = q.record().steps().stream().filter(s -> s.type().equals(CutStep.BUCK) && s.state() == StepState.PENDING).flatMap(s -> s.shown().stream()).flatMap(shown -> CutStep.wedge(shown).stream()).findFirst();
        work.stale = true;
    }

    @Override
    public void forgotten(final ClientStepQuery q) {
        works.remove(q.record().identity());
        sketch.remove(q.record().identity());
    }

    void clear() {
        works.clear();
        sketch.removeAll();
    }

    @Override
    public void hover(final ClientHover hover) {
        final Work work = works.get(hover.target());
        if (work != null) work.sketch.point(hover.sample().flatMap(PickSample::at).filter(Anchor.EntityPoint.class::isInstance).map(at -> ((Anchor.EntityPoint) at).local()));
    }

    void tick(final ClientLevel level, final Player player) {
        for (final Work work : works.values()) {
            if (work.log == null || work.log.isRemoved() || work.log.level() != level) work.log = log(level, work.id);
            // what somebody carries off shows no cuts, and nothing on it is taken hold of
            final Timber timber = work.log == null || work.log.held() ? null : work.log.timber().orElse(null);
            final boolean wedge = work.splitter.filter(tool -> tool.is(player.getOffhandItem())).isPresent();
            if (work.stale || timber != work.drawn || wedge != work.wedge) {
                work.stale = false;
                work.drawn = timber;
                work.wedge = wedge;
                draw(work, player);
            } else {
                deeper(level, work);
            }
        }
    }

    /** The log, once this client has it. It is looked for among the few things made of parts, not among all there is. */
    private static FelledLog log(final ClientLevel level, final UUID id) {
        for (final PartEntity<?> part : level.getPartEntities()) if (part.getParent() instanceof FelledLog log && log.getUUID().equals(id)) return log;
        return null;
    }

    private static void draw(final Work work, final Player player) {
        final Optional<Cuts> cuts = Optional.ofNullable(work.drawn).flatMap(Cuts::next);
        final Optional<ClientStep> step = cuts.flatMap(c -> work.stint.steps().stream().filter(s -> s.type().equals(CutStep.type(c)) && s.state() == StepState.PENDING).findFirst());
        if (step.isEmpty()) {
            work.sketch.clear();
            return;
        }
        work.sketch.draw(work.drawn, cuts.get(), step.get().shown().map(Cutting::read).orElse(Cutting.NONE), work.wedge, work.stint.holders().contains(player.getUUID()), player.level().getGameTime());
    }

    /** While somebody cuts: the cut a little deeper, and its sound. */
    private static void deeper(final ClientLevel level, final Work work) {
        final long now = level.getGameTime();
        work.sketch.deeper(now).filter(cut -> now - work.sounded >= STROKE).map(cut -> work.log.position().add(cut)).ifPresent(at -> {
            work.sounded = now;
            level.playLocalSound(at.x, at.y, at.z, PollardSounds.CHOP.get(), SoundSource.BLOCKS, 0.8F, 0.95F + 0.1F * level.random.nextFloat(), false);
        });
    }
}
