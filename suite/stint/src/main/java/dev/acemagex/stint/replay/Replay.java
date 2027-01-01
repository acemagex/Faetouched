package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.Moment;
import dev.acemagex.stint.api.StepType;
import dev.acemagex.stint.api.StintReplay;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.Workpiece;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * A recording played at another target (0.20.0, the second golem proof): the same acts in the same order, each through
 * {@code Stints.act}, so the step's own rules judge them afresh, with the recorded stint's luck (0.25.0). It stops at the first act
 * refused, or that comes out another way than it did, and says so when the two pieces differ in the end. Since 0.32.0 each act comes at the
 * rate of its kind of work ({@link Timing}), and when the work is ready for it ({@link StepType#moment}): the player's tempo and pauses are not read. How far it is stands in the stint's
 * record ({@link Rec.Played}). Internal.
 */
public final class Replay implements StintReplay {

    private final Recording rec;
    private final Work work;
    private final Rec.Played at;
    private final Timing timing;
    private final List<Object> acts;
    private final Map<String, ResourceLocation> types;
    /** The run of one step's acts that the next one is in, and the ticks before each. */
    private int from;
    private int[] gaps = {};
    private boolean waiting;
    private String stopped;
    private boolean done;

    /** The stint it plays on. */
    public interface Work {

        /** Hands a step an act; why not, when it was refused. */
        Optional<String> hand(String step, Object act);

        /** Whether the work is ready for an act. */
        default Moment moment(final String step, final Object act) {
            return Moment.NOW;
        }

        /** The ticks a step still has, where it has a limit. */
        default OptionalLong left(final String step) {
            return OptionalLong.empty();
        }

        /** Why the stint is no longer this replay's; empty while it is. */
        default Optional<String> lost() {
            return Optional.empty();
        }

        /** Whether the stint has ended. */
        boolean ended();

        /** The piece's cells, as it stands or as it last stood; none at a target that is no workpiece. */
        Optional<CellMask> cells();

        /** The worker lets go of it. */
        default void leave() { }
    }

    /** {@code acts}: the recording's, as {@link #acts} reads them at the piece. */
    Replay(final Recording rec, final List<Object> acts, final Rec.Played at, final Work work, final Timing timing) {
        this.rec = rec;
        this.acts = acts;
        this.at = at;
        this.work = work;
        this.timing = timing;
        this.types = types(rec);
    }

    /** What {@link #begin} did: a replay under way, or why there is none: then nothing was begun. */
    public record Begun(Optional<Replay> replay, String why) {
        static Begun not(final String why) {
            return new Begun(Optional.empty(), why);
        }
    }

    /** Begins the recorded stint at the target there, turned so, by a worker who stands near enough to hold it. */
    public static Begun begin(final Engine engine, final ServerPlayer worker, final Recording rec, final BlockPos at, final Rotation turn) {
        return begin(engine, worker, UUID.randomUUID(), rec, at, turn);
    }

    public static Begun begin(final Engine engine, final ServerPlayer worker, final UUID id, final Recording rec, final BlockPos at, final Rotation turn) {
        return begin(engine, worker, id, rec, at, turn, seq -> paced(rec, seq));
    }

    private static Timing paced(final Recording rec, final SequenceFile seq) {
        return Timing.paced(rec, types(rec), step -> seq.steps().get(seq.index(step)).settings(), type -> PaceFiles.of(type, rec.sequence()));
    }

    /** As above, its acts timed so: for the rows and trials that play them as they were recorded. */
    public static Begun begin(final Engine engine, final ServerPlayer worker, final UUID id, final Recording rec, final BlockPos at, final Rotation turn, final Function<SequenceFile, Timing> timing) {
        final Optional<Workpiece.Entity> piece = Workpiece.at(worker.serverLevel(), at);
        if (piece.isEmpty() && rec.start().cells().isPresent()) return Begun.not("there is no workpiece");
        final BlockPos low = piece.map(Workpiece.Entity::getBlockPos).orElse(at);
        // one lifted off half worked and put down has its stint on it, and no record
        if (piece.filter(p -> p.work().isPresent()).isPresent() || engine.at(worker.level().dimension(), low).filter(r -> !r.released()).isPresent()) return Begun.not("a stint is on that piece already");
        final Optional<SequenceFile> seq = sequence(engine, rec);
        if (seq.isEmpty()) return Begun.not("its target file " + rec.file() + " is gone");
        final Optional<String> unfit = rec.unfit(seq.get().id(), Recording.Step.of(seq.get()), Recording.Start.of(piece, seq.get(), turn));
        if (unfit.isPresent()) return Begun.not(unfit.get());
        final Read read = Read.of(rec, new Frame(low, turn));
        if (read.why().isPresent()) return Begun.not(read.why().get());
        final Rec.Played played = new Rec.Played(id, worker.getUUID(), turn, rec.scores());
        final StintStart s = engine.play(worker, rec.file(), new Touched.Block(low, Direction.UP, Vec3.atCenterOf(low)), played, rec.luck());
        if (!(s instanceof StintStart.Begun b)) return Begun.not("the stint did not begin: " + (s instanceof StintStart.Refused r ? r.reason().getString() : "its target file does not take what stands there"));
        return new Begun(Optional.of(new Replay(rec, read.acts(), played, new Live(engine, worker, b.record().identity(), played, piece.map(Workpiece.Entity::grid)), timing.apply(seq.get()))), "");
    }

    /** Goes on with one begun before: after a restart, or once the worker let go. */
    public static Begun resume(final Engine engine, final ServerPlayer worker, final UUID id, final Recording rec, final BlockPos at) {
        return resume(engine, worker, id, rec, at, seq -> paced(rec, seq));
    }

    public static Begun resume(final Engine engine, final ServerPlayer worker, final UUID id, final Recording rec, final BlockPos at, final Function<SequenceFile, Timing> timing) {
        final Optional<Workpiece.Entity> piece = Workpiece.at(worker.serverLevel(), at);
        final BlockPos low = piece.map(Workpiece.Entity::getBlockPos).orElse(at);
        final Optional<Rec> of = engine.file().at(worker.level().dimension(), low).filter(r -> !r.released);
        if (of.isEmpty()) return Begun.not("its stint is over");
        final Rec r = of.get();
        final Rec.Played played = r.played;
        if (played == null || !played.recording.equals(id) || !played.worker.equals(worker.getUUID())) return Begun.not("somebody else went on with the work");
        final Optional<SequenceFile> seq = sequence(engine, rec);
        if (seq.isEmpty() || !rec.steps().equals(Recording.Step.of(seq.get()))) return Begun.not("the steps of " + rec.sequence() + " changed since it was recorded");
        if (played.next >= rec.acts().size()) return Begun.not("every act of it was played");
        final Read read = Read.of(rec, new Frame(low, played.turn));
        if (read.why().isPresent()) return Begun.not(read.why().get());
        final StintStart s = engine.begin(worker, rec.file(), new Touched.Block(low, Direction.UP, Vec3.atCenterOf(low)));
        if (!(s instanceof StintStart.Resumed)) return Begun.not("the stint did not go on: " + (s instanceof StintStart.Refused no ? no.reason().getString() : "it is over"));
        return new Begun(Optional.of(new Replay(rec, read.acts(), played, new Live(engine, worker, r.identity(), played, piece.map(Workpiece.Entity::grid)), timing.apply(seq.get()))), "");
    }

    /** A recording's acts, or which of them cannot be read: asked before anything is begun. */
    private record Read(List<Object> acts, Optional<String> why) {
        static Read of(final Recording rec, final Frame there) {
            try {
                return new Read(Replay.acts(rec, there), Optional.empty());
            } catch (final IllegalStateException ex) {
                return new Read(List.of(), Optional.of(ex.getMessage()));
            }
        }
    }

    private static Optional<SequenceFile> sequence(final Engine engine, final Recording rec) {
        return engine.data().target(rec.file()).flatMap(t -> engine.data().sequence(t.sequence()));
    }

    /** The stint in the world. */
    private static final class Live implements Work {
        private final Engine engine;
        private final ServerPlayer worker;
        private final TargetIdentity id;
        private final Rec.Played played;
        private Optional<CellGrid> grid;

        Live(final Engine engine, final ServerPlayer worker, final TargetIdentity id, final Rec.Played played, final Optional<CellGrid> grid) {
            this.engine = engine;
            this.worker = worker;
            this.id = id;
            this.played = played;
            this.grid = grid;
        }

        private Optional<Rec> rec() {
            return engine.file().get(id).filter(r -> !r.released);
        }

        @Override
        public Optional<String> lost() {
            final Optional<Rec> r = rec();
            if (r.isEmpty()) return Optional.of("its stint is over");
            return r.get().played == played ? Optional.empty() : Optional.of("somebody else went on with the work");
        }

        @Override
        public Optional<String> hand(final String step, final Object act) {
            if (grid.isPresent()) {
                // a step takes an act on a piece it cannot see, and does nothing with it
                final Optional<CellGrid> now = standing(engine, id, grid.get().id());
                if (now.isEmpty()) return Optional.of("the piece is gone, replaced or not loaded");
                grid = now;
            }
            return engine.act(worker, id, step, act) instanceof ActResult.Refused r ? Optional.of(r.reason().getString()) : Optional.empty();
        }

        @Override
        public Moment moment(final String step, final Object act) {
            return engine.moment(worker, id, step, act);
        }

        @Override
        public OptionalLong left(final String step) {
            return engine.left(id, step);
        }

        @Override
        public boolean ended() {
            return rec().filter(r -> r.played == played).isEmpty();
        }

        @Override
        public Optional<CellMask> cells() {
            return grid.map(CellGrid::mask);
        }

        @Override
        public void leave() {
            rec().filter(r -> r.played == played).ifPresent(r -> engine.sessions().leave(worker, r));
        }
    }

    /** The cells of the piece at a stint's block, while it is loaded and still the same piece (a chunk read again makes them anew). */
    static Optional<CellGrid> standing(final Engine engine, final TargetIdentity id, final long piece) {
        final ServerLevel level = id.dimension().map(engine.server()::getLevel).orElse(null);
        if (level == null || !(id.id() instanceof TargetId.AtBlock b) || !level.isLoaded(b.pos())) return Optional.empty();
        return Workpiece.at(level, b.pos()).map(Workpiece.Entity::grid).filter(g -> g.id() == piece);
    }

    /** The recorded acts as they are handed over at a piece there. @throws IllegalStateException for one that cannot be read */
    public static List<Object> acts(final Recording rec, final Frame frame) {
        final Spot there = new Spot(frame);
        final Map<String, ResourceLocation> types = types(rec);
        final List<Object> out = new ArrayList<>(rec.acts().size());
        for (final Recording.Act a : rec.acts()) {
            final Optional<Object> act = Optional.ofNullable(types.get(a.step())).flatMap(ActForms::of).flatMap(f -> f.load(a.kept(), there).result());
            if (act.isEmpty()) throw new IllegalStateException("act " + (out.size() + 1) + " of " + rec.acts().size() + " cannot be read");
            out.add(act.get());
        }
        return out;
    }

    private static Map<String, ResourceLocation> types(final Recording rec) {
        return rec.steps().stream().collect(Collectors.toMap(Recording.Step::id, Recording.Step::type));
    }

    @Override
    public void tick() {
        if (over()) return;
        final Optional<String> lost = work.lost();
        if (lost.isPresent()) {
            stopped = lost.get();
            return;
        }
        waiting = false;
        while (!over() && at.since >= gap()) {
            final Recording.Act next = rec.acts().get(at.next);
            final Moment moment = work.moment(next.step(), acts.get(at.next));
            if (moment instanceof Moment.NotYet) {
                // its clock stands still, so what follows comes as long after it as ever
                waiting = true;
                return;
            }
            if (moment instanceof Moment.Never never) {
                stopped = which() + " can no longer be done: " + never.why().getString();
                return;
            }
            play(next, acts.get(at.next));
        }
        if (over()) return;
        at.elapsed++;
        at.since++;
    }

    /** The ticks between the act before the next one and that one. */
    private int gap() {
        if (gaps.length == 0 || at.next < from || at.next >= from + gaps.length) {
            final String step = rec.acts().get(at.next).step();
            from = at.next;
            while (from > 0 && rec.acts().get(from - 1).step().equals(step)) from--;
            int to = at.next + 1;
            while (to < acts.size() && rec.acts().get(to).step().equals(step)) to++;
            gaps = timing.gaps(from, acts.subList(from, to), at.next - from, work.left(step));
        }
        return gaps[at.next - from];
    }

    private String which() {
        return "act " + (at.next + 1) + " of " + rec.acts().size();
    }

    private void play(final Recording.Act a, final Object act) {
        final String which = which();
        final Optional<String> no = work.hand(a.step(), act);
        if (no.isPresent()) {
            stopped = which + " was not taken: " + no.get();
            return;
        }
        // counted in the tick it was taken in: the record that holds the count holds what the act did
        at.next++;
        at.since = 0;
        final int refused = ActForms.of(types.get(a.step())).orElseThrow().refused(act);
        if (refused != a.refused()) {
            stopped = which + " came out another way: " + refused + " of it refused, not " + a.refused();
            return;
        }
        if (at.next < rec.acts().size()) return;
        done = true;
        stopped = differs();
    }

    /** What is not as the recorded stint left it, once every act is played; null for nothing. */
    private String differs() {
        if (!work.ended()) return "every act was played, and the stint goes on";
        return work.cells().equals(rec.left().map(c -> Turn.cells(c, at.turn))) ? null : "every act was played, and the piece is not as the recorded one was left";
    }

    @Override
    public boolean over() {
        return done || stopped != null;
    }

    @Override
    public boolean waiting() {
        return waiting && !over();
    }

    @Override
    public Optional<String> stopped() {
        return Optional.ofNullable(stopped);
    }

    @Override
    public int played() {
        return at.next;
    }

    @Override
    public int elapsed() {
        return at.elapsed;
    }

    @Override
    public void leave() {
        if (!done) work.leave();
    }
}
