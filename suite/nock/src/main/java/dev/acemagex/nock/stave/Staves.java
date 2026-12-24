package dev.acemagex.nock.stave;

import dev.acemagex.heddle.api.RegisterHeddleEvent;
import net.neoforged.bus.api.IEventBus;

/** Roughing out: a stave set up in the world is carved to a rough bow by Stint's own carving ({@code data/nock/stint/}). What Nock adds to that. */
public final class Staves {

    private Staves() {
    }

    public static void register(final IEventBus modBus) {
        modBus.addListener(RegisterHeddleEvent.class, e -> {
            e.targetKind(StaveTarget.ID, StaveTarget::parse);
            e.outcome(RoughOut.ID, RoughOut::parse);
        });
    }
}
