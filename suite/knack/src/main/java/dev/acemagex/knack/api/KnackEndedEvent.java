package dev.acemagex.knack.api;

import java.util.Objects;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import org.jetbrains.annotations.ApiStatus;

/** Posted on the NeoForge bus, server thread, when a run of a knack ended. A notice. Since 0.1.0. */
public final class KnackEndedEvent extends PlayerEvent {

    private final ResourceLocation knack;
    private final KnackEndReason reason;

    @ApiStatus.Internal
    public KnackEndedEvent(final ServerPlayer player, final ResourceLocation knack, final KnackEndReason reason) {
        super(player);
        this.knack = Objects.requireNonNull(knack, "knack");
        this.reason = Objects.requireNonNull(reason, "reason");
    }

    @Override
    public ServerPlayer getEntity() {
        return (ServerPlayer) super.getEntity();
    }

    public ServerPlayer getPlayer() {
        return getEntity();
    }

    public ResourceLocation getKnack() {
        return knack;
    }

    public KnackEndReason getReason() {
        return reason;
    }
}
