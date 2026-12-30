package dev.acemagex.heddle.compat.kubejs;

import dev.acemagex.heddle.script.ScriptMedium;
import dev.latvian.mods.kubejs.event.KubeEvent;

/**
 * {@code HeddleEvents.medium}: a script engine answers the medium interface (documented in
 * suite/heddle/docs/scripts-services.md). A thin wrapper over the core's {@link ScriptMedium}.
 */
public final class MediumKubeEvent implements KubeEvent {

    private final ScriptMedium medium;

    MediumKubeEvent(final ScriptMedium medium) {
        this.medium = medium;
    }

    /** {@code event.engine('mypack:gases').emit(fn).read(fn).simulating(fn)}; one engine per load. */
    public ScriptMedium.Builder engine(final Object id) {
        return medium.engine(id);
    }
}
