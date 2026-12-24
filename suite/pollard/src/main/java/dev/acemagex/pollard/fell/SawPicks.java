package dev.acemagex.pollard.fell;

import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickReport;
import net.minecraft.resources.ResourceLocation;

/** What a held button on the back cut means: sawing from the press until it is let go, or until the player looks away. */
public final class SawPicks implements PickHandler {

    public static final ResourceLocation SCENE = SawStep.ID;

    @Override
    public void picked(final PickEvent event) {
        final PickReport report = event.report();
        switch (report.phase()) {
            case PRESS -> Acts.act(event.player(), report.target(), SawStep.ID, SawStep.Hold.PRESSED);
            case RELEASE -> Acts.act(event.player(), report.target(), SawStep.ID, SawStep.Hold.LET_GO);
            case CANCEL -> Acts.act(event.player(), report.target(), SawStep.ID, SawStep.Hold.BROKEN_OFF);
            case SAMPLES -> {
                if (!report.samples().get(report.samples().size() - 1).on()) Acts.act(event.player(), report.target(), SawStep.ID, SawStep.Hold.LET_GO);
            }
            default -> { }
        }
    }
}
