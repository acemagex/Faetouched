package dev.acemagex.stint.step;

import dev.acemagex.heddle.api.PickButton;
import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import dev.acemagex.heddle.api.PickReport;
import dev.acemagex.stint.api.ActResult;
import dev.acemagex.stint.api.RecordView;
import dev.acemagex.stint.api.StepState;
import dev.acemagex.stint.api.StepView;
import dev.acemagex.stint.api.StintApi;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;

/**
 * The server half of {@code stint:hammer}'s scene (0.8.0, docs/api-sketch-0.8.md, section 4): a click on one of the
 * client's volumes, keyed by the prop it stands on, becomes a {@link HammerStep.Blow} on the record's hammer step, also
 * while a step it ends is still open (the engine's {@code ended_by} decides). Heddle has already checked the report's
 * rate, timing and reach; the step checks the prop and the tool.
 */
public final class HammerPicks implements PickHandler {

    /** The scene's ID, the same on the client and here. */
    public static final ResourceLocation SCENE = HammerStep.ID;

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (r.phase() != PickPhase.CLICK) return;
        final Optional<RecordView> rec = StintApi.records(event.player().server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<String> step = step(rec.get());
        if (step.isEmpty()) return;
        // 0.15.0: the use button only rings a wedge, so it never ends the step before the hammer's, as a blow may
        final boolean tap = r.button() == PickButton.USE;
        if (tap && rec.get().steps().stream().filter(s -> s.state() == StepState.PENDING).findFirst().filter(s -> s.id().equals(step.get())).isEmpty()) return;
        final ActResult res = StintApi.stints().act(event.player(), rec.get().identity(), step.get(), new HammerStep.Blow(r.volume(), tap));
        if (res instanceof ActResult.Refused no) event.player().displayClientMessage(no.reason(), true);
    }

    /** The record's hammer step still to play. */
    static Optional<String> step(final RecordView r) {
        for (final StepView s : r.steps()) {
            if (s.type().equals(HammerStep.ID) && s.state() == StepState.PENDING) return Optional.of(s.id());
        }
        return Optional.empty();
    }
}
