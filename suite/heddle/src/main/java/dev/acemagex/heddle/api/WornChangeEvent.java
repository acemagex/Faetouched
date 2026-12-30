package dev.acemagex.heddle.api;

import java.util.Objects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingEvent;

/**
 * A worn stack changed ({@link Worn}): posted by Heddle on {@code NeoForge.EVENT_BUS}, on the server only, not
 * cancellable. From the game's {@code LivingEquipmentChangeEvent} for armour slots (in the entity's tick; also when an
 * entity joins a level or is cloned) and, with Curios installed, from Curios' {@code CurioChangeEvent} (cosmetic slots
 * left out). The stacks are the event's own: copy them before keeping them.
 *
 * <p>Since 0.11.0 (suite/heddle/docs/zone-watches-and-input.md).
 */
public final class WornChangeEvent extends LivingEvent {
    private final WornSlot slot;
    private final ItemStack from;
    private final ItemStack to;

    /** Heddle posts it; a mod listens. */
    public WornChangeEvent(final LivingEntity entity, final WornSlot slot, final ItemStack from, final ItemStack to) {
        super(entity);
        this.slot = Objects.requireNonNull(slot, "slot");
        this.from = Objects.requireNonNull(from, "from");
        this.to = Objects.requireNonNull(to, "to");
    }

    public WornSlot getSlot() {
        return slot;
    }

    public ItemStack getFrom() {
        return from;
    }

    public ItemStack getTo() {
        return to;
    }
}
