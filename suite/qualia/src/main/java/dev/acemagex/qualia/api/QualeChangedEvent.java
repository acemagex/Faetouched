package dev.acemagex.qualia.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.neoforged.bus.api.Event;

/**
 * Posted on NeoForge's game bus after a quale's stored value on an entity changed, on the logical server: one event per
 * quale that changed in a write. Not posted for item or fluid stacks, nor for a write that changed nothing. A value at
 * the quale's default is not stored, so {@link #oldValue()} or {@link #newValue()} is then the default, with
 * {@link #wasStored()} or {@link #isStored()} false. Listen with {@code NeoForge.EVENT_BUS.addListener(QualeChangedEvent.class, ...)};
 * KubeJS scripts get it as {@code QualiaEvents.entityChanged}. Since 0.4.0.
 *
 * <p><b>Posted only by Qualia</b> (B-114): a mod listens to it and never posts one; its constructor may change in any
 * release.
 */
public final class QualeChangedEvent extends Event {

    private final Entity entity;
    private final ResourceLocation quale;
    private final int oldValue;
    private final boolean wasStored;
    private final int newValue;
    private final boolean isStored;

    public QualeChangedEvent(final Entity entity, final ResourceLocation quale, final int oldValue, final boolean wasStored, final int newValue, final boolean isStored) {
        this.entity = Objects.requireNonNull(entity, "entity");
        this.quale = Objects.requireNonNull(quale, "quale");
        this.oldValue = oldValue;
        this.wasStored = wasStored;
        this.newValue = newValue;
        this.isStored = isStored;
    }

    /** The entity whose value changed. */
    public Entity entity() {
        return entity;
    }

    /** The quale. */
    public ResourceLocation quale() {
        return quale;
    }

    /** The stored whole number before (the default when none was stored). */
    public int oldValue() {
        return oldValue;
    }

    public boolean wasStored() {
        return wasStored;
    }

    /** The stored whole number after (the default when none is stored now). */
    public int newValue() {
        return newValue;
    }

    public boolean isStored() {
        return isStored;
    }
}
