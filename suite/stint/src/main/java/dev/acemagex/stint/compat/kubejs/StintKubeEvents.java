package dev.acemagex.stint.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

/** StintEvents, in server scripts. */
public interface StintKubeEvents {
    EventGroup GROUP = EventGroup.of("StintEvents");
    EventHandler BEGUN = GROUP.server("begun", () -> StintKubeEvent.class);
    EventHandler STEP_RESOLVED = GROUP.server("stepResolved", () -> StintKubeEvent.class);
    EventHandler COMPLETED = GROUP.server("completed", () -> StintKubeEvent.class);
    EventHandler FAILED = GROUP.server("failed", () -> StintKubeEvent.class);
    EventHandler ENDED = GROUP.server("ended", () -> StintKubeEvent.class);
}
