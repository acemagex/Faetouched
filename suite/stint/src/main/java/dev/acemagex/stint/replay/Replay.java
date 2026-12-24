package dev.acemagex.stint.replay;

import dev.acemagex.heddle.api.TargetIdentity;
import dev.acemagex.heddle.api.Touched;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.StintStart;
import dev.acemagex.stint.data.Defs.SequenceFile;
import dev.acemagex.stint.run.Engine;
import dev.acemagex.stint.work.Workpiece;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * A recording played at another piece (0.20.0, the second golem proof): the same acts at the same ticks, each through
 * {@code Stints.act}, so the step's own rules judge them afresh. It stops at the first act refused. Internal; only the server rows play one.
 */
public final class Replay {

    private final Recording rec;
    private final Frame there;
    private final long begun;
    /** Hands a step an act; why not, when it was refused. */
    private final BiFunction<String, Object, Optional<String>> hands;
    private final Strokes strokes = new Strokes();
    private final Map<String, ResourceLocation> types = new HashMap<>();
    private int next;
    private String stopped;

    public Replay(final Recording rec, final Frame there, final long begun, final BiFunction<String, Object, Optional<String>> hands) {
        this.rec = Objects.requireNonNull(rec, "rec");
        this.there = Objects.requireNonNull(there, "there");
        this.begun = begun;
        this.hands = Objects.requireNonNull(hands, "hands");
        for (final Recording.Step s : rec.steps()) types.put(s.id(), s.type());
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
        if (engine.at(worker.level().dimension(), low).filter(r -> !r.released()).isPresent()) return Begun.not("a stint is on that piece already");
        final Optional<SequenceFile> seq = engine.data().target(rec.file()).flatMap(t -> engine.data().sequence(t.sequence()));
        if (seq.isEmpty()) return Begun.not("its target file " + rec.file() + " is gone");
        final Optional<String> unfit = rec.unfit(seq.get().id(), Recording.Step.of(seq.get()), Recording.Start.of(piece, seq.get(), turn));
        if (unfit.isPresent()) return Begun.not(unfit.get());
        final StintStart s = engine.begin(worker, rec.file(), new Touched.Block(low, Direction.UP, Vec3.atCenterOf(low)));
        if (!(s instanceof StintStart.Begun b)) return Begun.not("the stint did not begin: " + (s instanceof StintStart.Refused r ? r.reason().getString() : s));
        final TargetIdentity id = b.record().identity();
        return new Begun(Optional.of(new Replay(rec, new Frame(low, turn), b.record().begun(),
                (step, act) -> engine.act(worker, id, step, act) instanceof ActResult.Refused r ? Optional.of(r.reason().getString()) : Optional.empty())), "");
    }

    /** Plays what is due by now; called each server tick. */
    public void tick(final long now) {
        while (!over() && begun + rec.acts().get(next).at() <= now) {
            final Recording.Act a = rec.acts().get(next);
            final Optional<ActForm<?>> form = Optional.ofNullable(types.get(a.step())).flatMap(ActForms::of);
            final Optional<?> act = form.flatMap(f -> f.load(a.kept(), there, strokes).result());
            final Optional<String> no = act.isEmpty() ? Optional.of("it cannot be read") : hands.apply(a.step(), act.get());
            if (no.isPresent()) stopped = "act " + (next + 1) + " of " + rec.acts().size() + " was not taken: " + no.get();
            else next++;
        }
    }

    /** Whether every act was played, or it stopped. */
    public boolean over() {
        return stopped != null || next >= rec.acts().size();
    }

    /** Why it stopped before its end. */
    public Optional<String> stopped() {
        return Optional.ofNullable(stopped);
    }
}
