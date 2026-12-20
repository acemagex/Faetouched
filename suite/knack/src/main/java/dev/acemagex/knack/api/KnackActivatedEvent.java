package dev.acemagex.knack.api;

import java.util.Objects;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.ApiStatus;

/** Posted on the NeoForge bus, server thread, after an activation acted ({@code ActivationResult.Started}, with or
 *  without a run), after the cost was taken and {@code on_activate} ran. A notice: not cancellable. Since 0.1.0. */
public final class KnackActivatedEvent extends PlayerEvent {

    private final KnackDefinition<?> knack;
    private final ItemStack stack;
    private final String slot;

    @ApiStatus.Internal
    public KnackActivatedEvent(final ServerPlayer player, final KnackDefinition<?> knack, final ItemStack stack, final String slot) {
        super(player);
        this.knack = Objects.requireNonNull(knack, "knack");
        this.stack = stack.copy();
        this.slot = Objects.requireNonNull(slot, "slot");
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) super.getEntity();
    }

    public ServerPlayer getPlayer() {
        return getEntity();
    }

    public KnackDefinition<?> getKnack() {
        return knack;
    }

    /** The main-hand stack, as it was (a copy). */
    public ItemStack getStack() {
        return stack.copy();
    }

    public String getSlot() {
        return slot;
    }
}
