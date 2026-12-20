package dev.acemagex.knack.compat.kubejs;

import dev.acemagex.knack.api.KnackActivatedEvent;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/** KnackEvents.activated: an activation acted, with or without a run. A notice: no cancel. */
public final class ActivatedKubeEvent implements KubeEvent {

    private final KnackActivatedEvent event;

    ActivatedKubeEvent(final KnackActivatedEvent event) {
        this.event = event;
    }

    public ServerPlayer getPlayer() {
        return event.getPlayer();
    }

    /** The knack's ID, as text. */
    public String getKnack() {
        return event.getKnack().id().toString();
    }

    /** The main-hand stack, as it was. */
    public ItemStack getStack() {
        return event.getStack();
    }

    public String getSlot() {
        return event.getSlot();
    }
}
