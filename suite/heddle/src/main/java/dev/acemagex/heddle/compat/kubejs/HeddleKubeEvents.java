package dev.acemagex.heddle.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

/** The event group server scripts see as {@code HeddleEvents}. */
public interface HeddleKubeEvents {

    EventGroup GROUP = EventGroup.of("HeddleEvents");

    /** {@code HeddleEvents.registerTypes(event => ...)}: conditions, quantities and outcomes as script functions. */
    EventHandler REGISTER_TYPES = GROUP.server("registerTypes", () -> RegisterTypesKubeEvent.class);

    /** {@code HeddleEvents.medium(event => ...)}: a script engine answering the medium interface. */
    EventHandler MEDIUM = GROUP.server("medium", () -> MediumKubeEvent.class);
}
