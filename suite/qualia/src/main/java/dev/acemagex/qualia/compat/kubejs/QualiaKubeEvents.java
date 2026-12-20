package dev.acemagex.qualia.compat.kubejs;

import dev.latvian.mods.kubejs.event.EventGroup;
import dev.latvian.mods.kubejs.event.EventHandler;

/** The event group server scripts see as {@code QualiaEvents} (0.4.0). */
public interface QualiaKubeEvents {

    EventGroup GROUP = EventGroup.of("QualiaEvents");

    /** {@code QualiaEvents.entityChanged(event => ...)}: a quale's stored value on an entity changed, on the server. */
    EventHandler ENTITY_CHANGED = GROUP.server("entityChanged", () -> EntityChangedKubeEvent.class);
}
