package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.CellGrid;
import dev.acemagex.heddle.api.CellWorld;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.heddle.api.PickSample;
import dev.acemagex.heddle.api.ReachQuery;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import dev.acemagex.stint.api.StrokeEnd;
import dev.acemagex.stint.work.HalfWorked;
import dev.acemagex.stint.work.Workpiece;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;

/**
 * The server half of {@code stint:trace}'s scene (docs/carving-and-tracing.md): a held stroke on the use button over
 * the client's trace volumes. Each sample of a {@code PRESS} or {@code SAMPLES} report becomes a {@link TraceStep.Sample}
 * act on the record's open trace step, with its point worked out here, never taken from the client beyond the face it
 * names: on a face volume ({@code f.<n>}) the face anchor's point; on the workpiece's cells volume ({@code cells}) the
 * centre of the hit cell's face, placed by Heddle's {@link CellWorld} at the workpiece (exact to a cell: Heddle's sample
 * carries no finer point, knowledge/archive/suite-api-sketches/stint/api-sketch-0.7.md, section 10, ask 1). On a source's own surface (0.23.0,
 * {@link SurfaceGrid}) the act names the cell, and the step places it.
 *
 * <p>0.16.0: a trace of one stroke also hears the press, a sample that misses and the end; any other is sent samples alone. The
 * click that lifts a piece ({@link HalfWorked#lifting}) begins no stroke: it would be the only one.
 */
public final class TracePicks implements PickHandler {

    public static final ResourceLocation SCENE = TraceStep.ID;
    /** The cells volume's key, on a carved workpiece. */
    public static final String CELLS = "cells";
    private static final CellGrid LAYOUT = CellGrid.empty(Workpiece.RESOLUTION, Workpiece.RESOLUTION, Workpiece.RESOLUTION, Workpiece.RESOLUTION);

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (r.phase() == PickPhase.CLICK) return;
        final ServerPlayer player = event.player();
        final Optional<RecordView> rec = StintApi.records(player.server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<StepView> step = openStep(rec.get());
        if (step.isEmpty()) return;
        final boolean one = step.get().stroke().isPresent();
        if (r.phase() == PickPhase.RELEASE || r.phase() == PickPhase.CANCEL) {
            if (one) act(player, rec.get(), step.get(), new TraceStep.Over(r.stroke(), how(player, rec.get(), r.phase())));
            return;
        }
        if (one && r.phase() == PickPhase.PRESS && (HalfWorked.lifting(player) || !act(player, rec.get(), step.get(), new TraceStep.Pressed(r.stroke())))) return;
        int seen = r.samples().size() - 1;
        while (seen >= 0 && !r.samples().get(seen).on()) seen--;
        for (int i = 0; i < r.samples().size(); i++) {
            final PickSample s = r.samples().get(i);
            final Optional<TraceStep.Sample> at = sample(player, rec.get(), r, s);
            // a miss is told only when the line is not seen again in the same report: the server knows when a report came, not when each sample was taken
            if (at.isEmpty() && (!one || s.on() || i < seen)) continue;
            if (!act(player, rec.get(), step.get(), at.isPresent() ? at.get().again(i < seen) : new TraceStep.Missed(r.stroke()))) return;
        }
    }

    /** What the step is told of a sample: the cell it hit on a source's own surface, else its point; empty for a miss. */
    private static Optional<TraceStep.Sample> sample(final ServerPlayer player, final RecordView rec, final PickReport r, final PickSample s) {
        if (r.volume().equals(SurfaceGrid.KEY)) return s.on() ? Optional.of(TraceStep.Sample.on(r.stroke(), s.part())) : Optional.empty();
        return point(player, rec, r.volume(), s).map(at -> new TraceStep.Sample(r.stroke(), at));
    }

    /** Whether the step took it. */
    private static boolean act(final ServerPlayer player, final RecordView rec, final StepView step, final TraceStep.Act act) {
        return !(StintApi.stints().act(player, rec.identity(), step.id(), act) instanceof ActResult.Refused);
    }

    /** A cancel comes from Heddle as the player logs out, dies or travels, and from their client as a screen opens or the other button begins a held stroke. */
    private static StrokeEnd how(final ServerPlayer player, final RecordView rec, final PickPhase phase) {
        if (phase == PickPhase.RELEASE) return StrokeEnd.RELEASED;
        return player.hasDisconnected() || !player.isAlive() || rec.identity().dimension().filter(d -> !d.equals(player.level().dimension())).isPresent()
                ? StrokeEnd.LEFT : StrokeEnd.INTERRUPTED;
    }

    /** A sample's point: a face anchor's own, or the centre of a workpiece cell's face; empty when it names nothing the server can place. */
    public static Optional<Vec3> point(final ServerPlayer player, final RecordView rec, final String volume, final PickSample s) {
        if (volume.equals(CELLS)) {
            final List<BlockPos> members = rec.target().members();
            if (members.size() != 1 || !LAYOUT.inside(s.part())) return Optional.empty();
            final Optional<CellWorld> w = HeddleApi.targets().cellWorld(player.server, rec.identity(), CarveStep.at(members.get(0)), CarveStep.POSE, Workpiece.RESOLUTION);
            if (w.isEmpty()) return Optional.empty();
            final Direction f = s.face();
            final Vec3 centre = new Vec3(LAYOUT.x(s.part()) + 0.5 + 0.5 * f.getStepX(), LAYOUT.y(s.part()) + 0.5 + 0.5 * f.getStepY(), LAYOUT.z(s.part()) + 0.5 + 0.5 * f.getStepZ());
            return Optional.of(w.get().toWorld(centre));
        }
        if (s.at().isPresent() && s.at().get() instanceof Anchor.Face a) return Optional.of(a.world());
        return Optional.empty();
    }

    /** 0.23.0: a sample on a source's surface is measured to the block face its middle is on, wherever on it the sample is; {@link TraceStep} measures to the cell. */
    @Override
    public double reach(final ReachQuery query) {
        return PickHandler.super.reach(query) + StintApi.records(query.player().server).get(query.target()).flatMap(TracePicks::openStep).map(s -> past(s.numbers())).orElse(0.0);
    }

    /** How far a surface goes past its middle; 0 for a trace on block faces. */
    static double past(final Map<String, Double> numbers) {
        return Math.hypot(numbers.getOrDefault(TraceStep.WIDE, 0.0), numbers.getOrDefault(TraceStep.HIGH, 0.0)) / 2;
    }

    static Optional<StepView> openStep(final RecordView r) {
        return r.steps().stream().filter(s -> s.type().equals(TraceStep.ID) && s.state() == StepState.PENDING).findFirst();
    }
}
