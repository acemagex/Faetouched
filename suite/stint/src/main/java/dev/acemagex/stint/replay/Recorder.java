package dev.acemagex.stint.replay;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.Target;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StintBegunEvent;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintEndedEvent;
import dev.acemagex.stint.api.StintRecording;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.data.Defs.StepDef;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.ActNotice;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.step.TraceStep;
import dev.acemagex.stint.work.Workpiece;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Rotation;
import org.slf4j.Logger;

/**
 * Records stints as players work them: for whoever asks through {@link RecordingsImpl}, and one for each asking of a server row's. It hears
 * the acts from the engine, and a stint's start and end from Stint's own events. In memory only: a restart loses what is under way. Internal.
 */
public final class Recorder implements ActNotice {

    private static final Logger LOG = LogUtils.getLogger();

    private final Engine engine;
    /** Whose next stint to record, and how its piece is turned: a workpiece has no front of its own, so whoever asks says it. */
    private final Map<UUID, Rotation> asked = new HashMap<>();
    private final Map<String, Running> running = new HashMap<>();
    private final Map<UUID, Recording> done = new HashMap<>();

    /** A log with the piece's own cells: the harvest may take the piece before the end is told. */
    private static final class Running {
        final ActLog log;
        final List<BiConsumer<ServerPlayer, StintRecording>> to;
        Optional<CellGrid> grid;

        Running(final ActLog log, final List<BiConsumer<ServerPlayer, StintRecording>> to, final Optional<CellGrid> grid) {
            this.log = log;
            this.to = to;
            this.grid = grid;
        }
    }

    public Recorder(final Engine engine) {
        this.engine = Objects.requireNonNull(engine, "engine");
    }

    /** Records the next stint this player begins, for a server row. */
    public void next(final ServerPlayer player, final Rotation turn) {
        asked.put(player.getUUID(), turn);
        done.remove(player.getUUID());
    }

    /** The last stint recorded for them, once it has ended. */
    public Optional<Recording> last(final ServerPlayer player) {
        return Optional.ofNullable(done.get(player.getUUID()));
    }

    public void begun(final StintBegunEvent e) {
        // one pruned there tells of no end
        running.remove(e.record().identity().asKey());
        final Optional<ServerPlayer> player = e.player();
        if (player.isEmpty()) return;
        final List<BiConsumer<ServerPlayer, StintRecording>> to = RecordingsImpl.INSTANCE.wanted(player.get());
        if (to.isEmpty() && !asked.containsKey(player.get().getUUID())) return;
        final RecordView r = e.record();
        final Optional<SequenceFile> seq = r.sequence().flatMap(id -> engine.data().sequence(id));
        final Target target = r.target();
        if (seq.isEmpty() || target.members().isEmpty()) return;
        final BlockPos at = target.members().get(0);
        final Rotation told = asked.remove(player.get().getUUID());
        final Rotation turn = told != null ? told : RecordingsImpl.turn(player.get().serverLevel().getBlockState(at));
        final long luck = engine.recordByKey(r.identity().asKey()).orElseThrow().luck;
        final Optional<Workpiece.Entity> piece = Workpiece.whole(player.get().serverLevel(), target.members());
        final ActLog log = new ActLog(r.targetFile(), seq.get().id(), Recording.Step.of(seq.get()), Recording.Start.of(piece, seq.get(), turn), new Frame(at, turn), luck, r.begun(), player.get().getUUID());
        lacking(seq.get()).ifPresent(log::lack);
        // what was drawn with the target is the target's, and another one's is another
        if (!r.numbers().isEmpty()) log.lack("its target has numbers of its own");
        running.put(r.identity().asKey(), new Running(log, to, piece.map(Workpiece.Entity::grid)));
    }

    /** Why no log of a stint of this sequence is whole. */
    static Optional<String> lacking(final SequenceFile seq) {
        // a click that ends the step before it is asked for twice, and the first of the two is refused: it is in no log
        return seq.steps().stream().anyMatch(d -> d.endedBy().isPresent()) ? Optional.of("a step of its sequence is ended by an act of another") : Optional.empty();
    }

    @Override
    public void taken(final Rec r, final StepDef step, final Optional<ServerPlayer> player, final Object act) {
        final Running run = running.get(r.identity().asKey());
        if (run == null) return;
        // put there again under the stint, by a command or another mod
        if (run.grid.isPresent()) {
            final Optional<CellGrid> now = Replay.standing(engine, r.identity(), run.grid.get().id());
            if (now.isEmpty()) run.log.lack("its piece was replaced while it was worked");
            else run.grid = now;
        }
        run.log.taken(player.map(ServerPlayer::getUUID), step.id(), step.typeId(), step.settings(), act, engine.now());
    }

    @Override
    public void drew(final Rec r, final List<ItemStack> stacks) {
        final Running run = running.get(r.identity().asKey());
        if (run != null) for (final ItemStack s : stacks) run.log.drew(BuiltInRegistries.ITEM.getKey(s.getItem()), s.getCount());
    }

    /** However it ended: a ruined carving is a recording too, though one for the rows alone. */
    public void ended(final StintEndedEvent e) {
        final Running run = running.remove(e.record().identity().asKey());
        if (run == null) return;
        run.log.ended(e.reason() == StintEndReason.COMPLETED || e.reason() == StintEndReason.FAILED, run.grid.map(CellGrid::mask), engine.now());
        final Map<String, Double> scores = new LinkedHashMap<>();
        for (final var s : e.record().steps()) s.score().ifPresent(v -> scores.put(s.id(), v));
        run.log.scored(scores);
        // the acts are only those of the rest of it: played on a line with nothing traced, they would leave it half done
        if (e.record().steps().stream().anyMatch(s -> s.numbers().containsKey(TraceStep.GIVEN))) run.log.lack("a line of it was traced in part before it began");
        final Recording rec = run.log.recording();
        if (run.to.isEmpty()) {
            done.put(run.log.player(), rec);
            return;
        }
        if (e.reason() != StintEndReason.COMPLETED || rec.lacks().isPresent() || e.player().isEmpty()) {
            LOG.debug("Stint: {} gives no recording: {}", e.record().identity().asKey(), rec.lacks().orElse("it ended " + e.reason()));
            return;
        }
        for (final BiConsumer<ServerPlayer, StintRecording> t : run.to) {
            try {
                t.accept(e.player().get(), rec);
            } catch (final RuntimeException ex) {
                LOG.error("Stint: who was given a recording threw: {}", ex.toString(), ex);
            }
        }
    }
}
