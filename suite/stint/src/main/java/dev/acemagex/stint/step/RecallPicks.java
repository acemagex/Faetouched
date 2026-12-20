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
import net.minecraft.server.level.ServerPlayer;

/**
 * The server half of the memory step's scene (docs/api-sketch-0.3.md, section 4): a left-click on one of the holder's
 * face volumes (keys {@code f.<member index>.<face index>}, as set_props') is an answer at the point clicked; a
 * right-click asks for the showing again. Both reach the record's open recall step through {@code Stints.act}, which
 * checks the holder; the step judges the point. Heddle has already checked the report's rate, order, time and reach.
 */
public final class RecallPicks implements PickHandler {

    public static final ResourceLocation SCENE = RecallStep.ID;

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (r.phase() != PickPhase.CLICK || r.samples().isEmpty()) return;
        final ServerPlayer player = event.player();
        final Optional<RecordView> rec = StintApi.records(player.server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<String> step = openStep(rec.get());
        if (step.isEmpty()) return;
        final ActResult res;
        if (r.button() == PickButton.USE) {
            res = StintApi.stints().act(player, rec.get().identity(), step.get(), new RecallStep.RecallAct.Replay());
        } else {
            // an answer needs the point clicked: a click whose sample carries none counts as no answer, never a centre one
            if (r.samples().get(0).at().isEmpty()) return;
            final Optional<SetPropsPicks.Place> p = SetPropsPicks.parse(r.volume(), rec.get().target().members(), r.samples().get(0));
            if (p.isEmpty()) return;
            res = StintApi.stints().act(player, rec.get().identity(), step.get(), new RecallStep.RecallAct.Answer(p.get().pos(), p.get().face(), p.get().u(), p.get().v()));
        }
        if (res instanceof ActResult.Refused no) player.displayClientMessage(no.reason(), true);
    }

    private static Optional<String> openStep(final RecordView r) {
        for (final StepView s : r.steps()) {
            if (s.type().equals(RecallStep.ID) && s.state() == StepState.PENDING) return Optional.of(s.id());
        }
        return Optional.empty();
    }
}
