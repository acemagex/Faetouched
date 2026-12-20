package dev.acemagex.knack.compat.kubejs;

import dev.acemagex.knack.api.KnackEndedEvent;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.server.level.ServerPlayer;

/** KnackEvents.ended: a run ended. A notice. */
public final class EndedKubeEvent implements KubeEvent {

    private final KnackEndedEvent event;

    EndedKubeEvent(final KnackEndedEvent event) {
        this.event = event;
    }

    public ServerPlayer getPlayer() {
        return event.getPlayer();
    }

    /** The knack's ID, as text. */
    public String getKnack() {
        return event.getKnack().toString();
    }

    /** One of ACTIVATED_AGAIN, RAN_OUT, DEATH, RELOAD, GAME_MODE, OUTRANKED, STOPPED, GONE. */
    public String getReason() {
        return event.getReason().name();
    }
}
