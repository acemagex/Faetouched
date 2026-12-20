package dev.acemagex.stint.compat.kubejs;

import dev.acemagex.stint.api.StepResolvedEvent;
import dev.acemagex.stint.api.StintEndedEvent;
import dev.acemagex.stint.api.StintEvent;
import dev.latvian.mods.kubejs.event.KubeEvent;
import net.minecraft.server.level.ServerPlayer;

/**
 * One of StintEvents' notices (begun, stepResolved, completed, failed, ended): the record as it stood, the player who
 * acted (null when none), and for a step or an end its reason. Notices, never cancellable.
 */
public final class StintKubeEvent implements KubeEvent {

    private final StintEvent event;

    StintKubeEvent(final StintEvent event) {
        this.event = event;
    }

    /** The player who acted, or null. */
    public ServerPlayer getPlayer() {
        return event.player().orElse(null);
    }

    /** The record, read only. */
    public StintScript.Record getRecord() {
        return new StintScript.Record(event.record());
    }

    /** The target's identity key, as text. */
    public String getTarget() {
        return event.record().identity().asKey();
    }

    /** For stepResolved, the step's ID; otherwise null. */
    public String getStep() {
        return event instanceof StepResolvedEvent s ? s.step().id() : null;
    }

    /** For stepResolved, the step's state (PASSED, FAILED, SKIPPED); otherwise null. */
    public String getState() {
        return event instanceof StepResolvedEvent s ? s.step().state().name() : null;
    }

    /** For stepResolved a StepReason, for completed, failed and ended a StintEndReason, as text; for begun null. */
    public String getReason() {
        if (event instanceof StepResolvedEvent s) return s.reason().name();
        if (event instanceof StintEndedEvent e) return e.reason().name();
        return null;
    }

    /** For a failure, its reason's text (a step type's own, or the disturbed zone's cause); otherwise null. */
    public String getDetail() {
        return event instanceof StintEndedEvent e ? e.detail().map(c -> c.getString()).orElse(null) : null;
    }
}
