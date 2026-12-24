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
 * The server half of {@code stint:trace}'s scene (docs/api-sketch-0.7.md, 5.3): a held stroke on the use button over
 * the client's trace volumes. Each sample of a {@code PRESS} or {@code SAMPLES} report becomes a {@link TraceStep.Sample}
 * act on the record's open trace step, with its point worked out here, never taken from the client beyond the face it
 * names: on a face volume ({@code f.<n>}) the face anchor's point; on the workpiece's cells volume ({@code cells}) the
 * centre of the hit cell's face, placed by Heddle's {@link CellWorld} at the workpiece (exact to a cell: Heddle's sample
 * carries no finer point, docs/api-sketch-0.7.md section 10, ask 1). On a source's own surface (0.17.0, {@link SurfaceGrid})
 * the act names the cell, and the step places it.
 */
public final class TracePicks implements PickHandler {

    public static final ResourceLocation SCENE = TraceStep.ID;
    /** The cells volume's key, on a carved workpiece. */
    public static final String CELLS = "cells";
    private static final CellGrid LAYOUT = CellGrid.empty(Workpiece.RESOLUTION, Workpiece.RESOLUTION, Workpiece.RESOLUTION, Workpiece.RESOLUTION);

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (r.phase() != PickPhase.SAMPLES && r.phase() != PickPhase.PRESS) return;
        final ServerPlayer player = event.player();
        final Optional<RecordView> rec = StintApi.records(player.server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<String> step = openStep(rec.get()).map(StepView::id);
        if (step.isEmpty()) return;
        for (final PickSample s : r.samples()) {
            final Optional<TraceStep.Sample> sample = r.volume().equals(SurfaceGrid.KEY)
                    ? s.on() ? Optional.of(TraceStep.Sample.on(r.stroke(), s.part())) : Optional.empty()
                    : point(player, rec.get(), r.volume(), s).map(at -> new TraceStep.Sample(r.stroke(), at));
            if (sample.isEmpty()) continue;
            final ActResult res = StintApi.stints().act(player, rec.get().identity(), step.get(), sample.get());
            if (res instanceof ActResult.Refused) return;
        }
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

    /** 0.17.0: a sample on a source's surface is measured to the block face its middle is on, wherever on it the sample is; {@link TraceStep} measures to the cell. */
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
