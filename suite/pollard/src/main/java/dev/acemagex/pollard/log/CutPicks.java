package dev.acemagex.pollard.log;

import dev.acemagex.heddle.api.Anchor;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.pollard.fell.Acts;
import dev.acemagex.pollard.rules.Cuts;
import dev.acemagex.pollard.rules.Timber;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import net.minecraft.resources.ResourceLocation;

/**
 * What a button held on a lying log means: cutting where it points, until it is let go or the player looks away. Limbs are cut
 * one after another as the hold goes along the log; a length is cut where the button went down, and nowhere else in that hold.
 */
public final class CutPicks implements PickHandler {

    public static final ResourceLocation SCENE = ResourceLocation.fromNamespaceAndPath("pollard", "cut");

    @Override
    public void picked(final PickEvent event) {
        final PickReport report = event.report();
        final RecordView stint = StintApi.records(event.player().server).get(report.target()).orElse(null);
        final Timber timber = LogKind.log(event.player().server, report.target()).flatMap(FelledLog::timber).orElse(null);
        if (stint == null || timber == null) return;
        for (final Cuts cuts : Cuts.values()) {
            for (final StepView step : stint.steps()) {
                if (!step.type().equals(CutStep.type(cuts)) || step.state() != StepState.PENDING) continue;
                final int now = step.numbers().getOrDefault(CutStep.AT, 0.0).intValue();
                final int meant = meant(report, cuts, timber, now);
                if (meant != now) Acts.act(event.player(), report.target(), step.type(), new CutStep.Hold(meant));
                return;
            }
        }
    }

    private static int meant(final PickReport report, final Cuts cuts, final Timber timber, final int now) {
        if (report.phase() == PickPhase.RELEASE || report.phase() == PickPhase.CANCEL) return 0;
        if (!(report.samples().get(report.samples().size() - 1).at().orElse(null) instanceof Anchor.EntityPoint on)) return 0;
        return cuts == Cuts.LENGTHS && report.phase() != PickPhase.PRESS ? now : cuts.meant(timber, on.local(), now);
    }
}
