package dev.acemagex.pollard.fell;

import dev.acemagex.heddle.api.PickEvent;
import dev.acemagex.heddle.api.PickHandler;
import dev.acemagex.heddle.api.PickPhase;
import net.minecraft.resources.ResourceLocation;

/** A click on a place in the back cut sets a wedge there. */
public final class WedgesPicks implements PickHandler {

    public static final ResourceLocation SCENE = WedgesStep.ID;

    @Override
    public void picked(final PickEvent event) {
        final int n = WedgesStep.place(event.report().volume());
        if (event.report().phase() == PickPhase.CLICK && n >= 0) Acts.act(event.player(), event.report().target(), WedgesStep.ID, new WedgesStep.Place(n));
    }
}
