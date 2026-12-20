package dev.acemagex.qualia.compat.kubejs;

import dev.acemagex.qualia.api.QualeChangedEvent;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.world.entity.Entity;

/**
 * {@code QualiaEvents.entityChanged}: one quale's stored value on an entity changed (suite/qualia/docs/scripts.md).
 * A thin wrapper over Qualia's {@link QualeChangedEvent}; read-only.
 */
public final class EntityChangedKubeEvent implements KubeEvent {

    private final QualeChangedEvent event;

    EntityChangedKubeEvent(final QualeChangedEvent event) {
        this.event = event;
    }

    /** The entity whose value changed. */
    public Entity getEntity() {
        return event.entity();
    }

    /** The quale's ID, as text. */
    public String getQuale() {
        return event.quale().toString();
    }

    /** The stored whole number before (the default when none was stored). */
    public int getOldValue() {
        return event.oldValue();
    }

    /** The stored whole number after (the default when none is stored now). */
    public int getNewValue() {
        return event.newValue();
    }

    public boolean getWasStored() {
        return event.wasStored();
    }

    public boolean getIsStored() {
        return event.isStored();
    }
}
