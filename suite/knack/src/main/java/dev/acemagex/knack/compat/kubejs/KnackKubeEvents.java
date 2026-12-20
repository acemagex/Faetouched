package dev.acemagex.knack.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

/** KnackEvents, in server scripts. */
public interface KnackKubeEvents {
    EventGroup GROUP = EventGroup.of("KnackEvents");
    EventHandler ACTIVATED = GROUP.server("activated", () -> ActivatedKubeEvent.class);
    EventHandler ENDED = GROUP.server("ended", () -> EndedKubeEvent.class);
}
