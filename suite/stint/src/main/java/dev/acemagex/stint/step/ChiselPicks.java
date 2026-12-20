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
import net.minecraft.world.phys.Vec3;

/**
 * The server half of {@code stint:chisel}'s scene (0.11.0): a click of the use button on the holder's volume of the faces
 * the line lies on becomes a cut on the record's open chisel step, at the point {@link TracePicks#point} works out here.
 * Heddle has already checked the report's rate, timing and reach; the step checks the tool and the line.
 */
public final class ChiselPicks implements PickHandler {

    /** The scene's ID, the same on the client and here. */
    public static final ResourceLocation SCENE = ChiselStep.ID;

    @Override
    public void picked(final PickEvent event) {
        final PickReport r = event.report();
        if (r.phase() != PickPhase.CLICK || r.button() != PickButton.USE || r.samples().isEmpty()) return;
        final ServerPlayer player = event.player();
        final Optional<RecordView> rec = StintApi.records(player.server).get(r.target());
        if (rec.isEmpty()) return;
        final Optional<String> step = openStep(rec.get());
        if (step.isEmpty()) return;
        final Optional<Vec3> at = TracePicks.point(player, rec.get(), r.volume(), r.samples().get(0));
        if (at.isEmpty()) return;
        final ActResult res = StintApi.stints().act(player, rec.get().identity(), step.get(), new ChiselStep.Cut(at.get(), r.samples().get(0).face()));
        if (res instanceof ActResult.Refused no) player.displayClientMessage(no.reason(), true);
    }

    /** The record's open chisel step. */
    static Optional<String> openStep(final RecordView r) {
        for (final StepView s : r.steps()) {
            if (s.type().equals(ChiselStep.ID) && s.state() == StepState.PENDING) return Optional.of(s.id());
        }
        return Optional.empty();
    }
}
