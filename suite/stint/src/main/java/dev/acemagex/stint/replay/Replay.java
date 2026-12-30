package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.ActForm;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.StintReplay;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.record.Rec;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.Workpiece;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * A recording played at another target (0.20.0, the second golem proof): the same acts at the same ticks of work, each through
 * {@code Stints.act}, so the step's own rules judge them afresh, with the recorded stint's luck (0.25.0). It stops at the first act
 * refused, or that comes out another way than it did, and says so when the two pieces differ in the end. How far it is stands in the stint's
 * record ({@link Rec.Played}). Internal.
 */
public final class Replay implements StintReplay {

    private final Recording rec;
    private final Spot there;
    private final Work work;
    private final Rec.Played at;
    private final Map<String, ResourceLocation> types;
    private String stopped;
    private boolean done;

    /** The stint it plays on. */
    public interface Work {

        /** Hands a step an act; why not, when it was refused. */
        Optional<String> hand(String step, Object act);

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

    Replay(final Recording rec, final BlockPos origin, final Rec.Played at, final Work work) {
        this.rec = rec;
        this.there = new Spot(new Frame(origin, at.turn));
        this.at = at;
        this.work = work;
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
        final Optional<Workpiece.Entity> piece = Workpiece.at(worker.serverLevel(), at);
        if (piece.isEmpty() && rec.start().cells().isPresent()) return Begun.not("there is no workpiece");
        final BlockPos low = piece.map(Workpiece.Entity::getBlockPos).orElse(at);
        // one lifted off half worked and put down has its stint on it, and no record
        if (piece.filter(p -> p.work().isPresent()).isPresent() || engine.at(worker.level().dimension(), low).filter(r -> !r.released()).isPresent()) return Begun.not("a stint is on that piece already");
        final Optional<SequenceFile> seq = sequence(engine, rec);
        if (seq.isEmpty()) return Begun.not("its target file " + rec.file() + " is gone");
        final Optional<String> unfit = rec.unfit(seq.get().id(), Recording.Step.of(seq.get()), Recording.Start.of(piece, seq.get(), turn));
        if (unfit.isPresent()) return Begun.not(unfit.get());
        final Rec.Played played = new Rec.Played(id, worker.getUUID(), turn, rec.scores());
        final StintStart s = engine.play(worker, rec.file(), new Touched.Block(low, Direction.UP, Vec3.atCenterOf(low)), played, rec.luck());
        if (!(s instanceof StintStart.Begun b)) return Begun.not("the stint did not begin: " + (s instanceof StintStart.Refused r ? r.reason().getString() : "its target file does not take what stands there"));
        return new Begun(Optional.of(new Replay(rec, low, played, new Live(engine, worker, b.record().identity(), played, piece.map(Workpiece.Entity::grid)))), "");
    }

    /** Goes on with one begun before: after a restart, or once the worker let go. */
    public static Begun resume(final Engine engine, final ServerPlayer worker, final UUID id, final Recording rec, final BlockPos at) {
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
        final StintStart s = engine.begin(worker, rec.file(), new Touched.Block(low, Direction.UP, Vec3.atCenterOf(low)));
        if (!(s instanceof StintStart.Resumed)) return Begun.not("the stint did not go on: " + (s instanceof StintStart.Refused no ? no.reason().getString() : "it is over"));
        return new Begun(Optional.of(new Replay(rec, low, played, new Live(engine, worker, r.identity(), played, piece.map(Workpiece.Entity::grid)))), "");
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

    /** The recorded acts as they are handed over at a piece there. */
    public static List<Object> acts(final Recording rec, final Frame there) {
        final Spot spot = new Spot(there);
        final Map<String, ResourceLocation> types = types(rec);
        return rec.acts().stream().map(a -> ActForms.of(types.get(a.step())).orElseThrow().load(a.kept(), spot).getOrThrow()).toList();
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
        while (!over() && rec.acts().get(at.next).at() <= at.elapsed) play(rec.acts().get(at.next));
        if (!over()) at.elapsed++;
    }

    private void play(final Recording.Act a) {
        final Optional<ActForm<Object, Object>> form = Optional.ofNullable(types.get(a.step())).flatMap(ActForms::of);
        final Optional<Object> act = form.flatMap(f -> f.load(a.kept(), there).result());
        final String which = "act " + (at.next + 1) + " of " + rec.acts().size();
        final Optional<String> no = act.isEmpty() ? Optional.of("it cannot be read") : work.hand(a.step(), act.get());
        if (no.isPresent()) {
            stopped = which + " was not taken: " + no.get();
            return;
        }
        // counted in the tick it was taken in: the record that holds the count holds what the act did
        at.next++;
        final int refused = form.orElseThrow().refused(act.get());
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
        return work.cells().equals(rec.left().map(c -> Turn.cells(c, there.turn()))) ? null : "every act was played, and the piece is not as the recorded one was left";
    }

    @Override
    public boolean over() {
        return done || stopped != null;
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
