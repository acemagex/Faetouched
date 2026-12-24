package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellMask;
import dev.acemagex.heddle.api.TargetId;
import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.Workpiece;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * A recording played at another piece (0.20.0, the second golem proof): the same acts at the same ticks, each through
 * {@code Stints.act}, so the step's own rules judge them afresh. It stops at the first act refused, or that comes out another way
 * than it did, and says so when the two pieces differ in the end. Internal; only the server rows play one.
 */
public final class Replay {

    private final Recording rec;
    private final Frame there;
    private final long begun;
    private final Work work;
    private final Strokes strokes = new Strokes();
    private final Map<String, ResourceLocation> types;
    private int next;
    private String stopped;

    /** The stint it plays on. */
    public interface Work {

        /** Hands a step an act; why not, when it was refused. */
        Optional<String> hand(String step, Object act);

        /** Whether the stint has ended. */
        boolean ended();

        /** The piece's cells, as it stands or as it last stood. */
        Optional<CellMask> cells();
    }

    public Replay(final Recording rec, final Frame there, final long begun, final Work work) {
        this.rec = Objects.requireNonNull(rec, "rec");
        this.there = Objects.requireNonNull(there, "there");
        this.begun = begun;
        this.work = Objects.requireNonNull(work, "work");
        this.types = types(rec);
    }

    /** What {@link #begin} did: a replay under way, or why there is none: then nothing was begun. */
    public record Begun(Optional<Replay> replay, String why) {
        private static Begun not(final String why) {
            return new Begun(Optional.empty(), why);
        }
    }

    /** Begins the recorded stint at the piece there, turned so, by a worker who stands near enough to hold it. */
    public static Begun begin(final Engine engine, final ServerPlayer worker, final Recording rec, final BlockPos at, final Rotation turn) {
        final Optional<Workpiece.Entity> piece = Workpiece.at(worker.serverLevel(), at);
        if (piece.isEmpty()) return Begun.not("there is no workpiece");
        final BlockPos low = piece.get().getBlockPos();
        // one lifted off half worked and put down has its stint on it, and no record
        if (piece.get().work().isPresent() || engine.at(worker.level().dimension(), low).filter(r -> !r.released()).isPresent()) return Begun.not("a stint is on that piece already");
        final Optional<SequenceFile> seq = engine.data().target(rec.file()).flatMap(t -> engine.data().sequence(t.sequence()));
        if (seq.isEmpty()) return Begun.not("its target file " + rec.file() + " is gone");
        final Optional<String> unfit = rec.unfit(seq.get().id(), Recording.Step.of(seq.get()), Recording.Start.of(piece, seq.get(), turn));
        if (unfit.isPresent()) return Begun.not(unfit.get());
        final StintStart s = engine.begin(worker, rec.file(), new Touched.Block(low, Direction.UP, Vec3.atCenterOf(low)));
        if (!(s instanceof StintStart.Begun b)) return Begun.not("the stint did not begin: " + (s instanceof StintStart.Refused r ? r.reason().getString() : s));
        final TargetIdentity id = b.record().identity();
        final CellGrid first = piece.get().grid();
        return new Begun(Optional.of(new Replay(rec, new Frame(low, turn), b.record().begun(), new Work() {
            private CellGrid grid = first;

            @Override public Optional<String> hand(final String step, final Object act) {
                // a step takes an act on a piece it cannot see, and does nothing with it
                final Optional<CellGrid> now = standing(engine, id, first.id());
                if (now.isEmpty()) return Optional.of("the piece is gone, replaced or not loaded");
                grid = now.get();
                return engine.act(worker, id, step, act) instanceof ActResult.Refused r ? Optional.of(r.reason().getString()) : Optional.empty();
            }

            @Override public boolean ended() {
                return engine.at(id.dimension().orElseThrow(), low).filter(r -> !r.released()).isEmpty();
            }

            @Override public Optional<CellMask> cells() {
                return Optional.of(grid.mask());
            }
        })), "");
    }

    /** The cells of the piece at a stint's block, while it is loaded and still the same piece (a chunk read again makes them anew). */
    static Optional<CellGrid> standing(final Engine engine, final TargetIdentity id, final long piece) {
        final ServerLevel level = id.dimension().map(engine.server()::getLevel).orElse(null);
        if (level == null || !(id.id() instanceof TargetId.AtBlock b) || !level.isLoaded(b.pos())) return Optional.empty();
        return Workpiece.at(level, b.pos()).map(Workpiece.Entity::grid).filter(g -> g.id() == piece);
    }

    /** The recorded acts as they are handed over at a piece there. */
    public static List<Object> acts(final Recording rec, final Frame there) {
        final Strokes strokes = new Strokes();
        final Map<String, ResourceLocation> types = types(rec);
        return rec.acts().stream().<Object>map(a -> ActForms.of(types.get(a.step())).orElseThrow().load(a.kept(), there, strokes).getOrThrow()).toList();
    }

    private static Map<String, ResourceLocation> types(final Recording rec) {
        return rec.steps().stream().collect(Collectors.toMap(Recording.Step::id, Recording.Step::type));
    }

    /** Plays what is due by now; called each server tick. */
    public void tick(final long now) {
        while (!over() && begun + rec.acts().get(next).at() <= now) {
            final Recording.Act a = rec.acts().get(next);
            final Optional<ActForm<?>> form = Optional.ofNullable(types.get(a.step())).flatMap(ActForms::of);
            final Optional<?> act = form.flatMap(f -> f.load(a.kept(), there, strokes).result());
            final Optional<String> no = act.isEmpty() ? Optional.of("it cannot be read") : work.hand(a.step(), act.get());
            final String which = "act " + (next + 1) + " of " + rec.acts().size();
            if (no.isPresent()) {
                stopped = which + " was not taken: " + no.get();
                return;
            }
            final int refused = form.orElseThrow().refused(act.get());
            if (refused != a.refused()) {
                stopped = which + " came out another way: " + refused + " of it refused, not " + a.refused();
                return;
            }
            if (++next == rec.acts().size()) stopped = differs();
        }
    }

    /** What is not as the recorded stint left it, once every act is played; null for nothing. */
    private String differs() {
        if (!work.ended()) return "every act was played, and the stint goes on";
        return work.cells().equals(rec.left().map(c -> Turn.cells(c, there.turn()))) ? null : "every act was played, and the piece is not as the recorded one was left";
    }

    /** Whether every act was played, or it stopped; {@link #stopped} tells which. */
    public boolean over() {
        return stopped != null || next >= rec.acts().size();
    }

    /** Why it stopped before its end, or what differs after it; empty for a replay that came out the same. */
    public Optional<String> stopped() {
        return Optional.ofNullable(stopped);
    }
}
