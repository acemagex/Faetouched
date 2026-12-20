package dev.acemagex.knack.behaviour;

import dev.acemagex.knack.api.RegisterKnackEvent;
import dev.acemagex.knack.behaviour.burst.Burst;
import dev.acemagex.knack.behaviour.ramp.Ramp;

/** Knack's own behaviours, each in files of its own (segments 3 and 4 fill them; this file stays as the core wrote it). */
public final class Builtins {

    private Builtins() {
    }

    public static void register(final RegisterKnackEvent e) {
        Ramp.register(e);
        Burst.register(e);
    }
}
