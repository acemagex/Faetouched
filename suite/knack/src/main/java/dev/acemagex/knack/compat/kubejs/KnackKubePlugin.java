package dev.acemagex.knack.compat.kubejs;

import dev.acemagex.knack.Knack;
import dev.acemagex.knack.api.KnackActivatedEvent;
import dev.acemagex.knack.api.KnackEndedEvent;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Knack's KubeJS plugin, loaded only with KubeJS (through kubejs.plugins.txt): the events KnackEvents.activated and
 * KnackEvents.ended (notices, no cancel) and a read-only Knack object, in server scripts only. Scripts change knacks
 * through Heddle's own binding running Knack's outcomes; they never hook into a behaviour.
 */
public final class KnackKubePlugin implements KubeJSPlugin {

    @Override
    public void init() {
        NeoForge.EVENT_BUS.addListener(KnackActivatedEvent.class, e -> {
            if (KnackKubeEvents.ACTIVATED.hasListeners()) KnackKubeEvents.ACTIVATED.post(ScriptType.SERVER, new ActivatedKubeEvent(e));
        });
        NeoForge.EVENT_BUS.addListener(KnackEndedEvent.class, e -> {
            if (KnackKubeEvents.ENDED.hasListeners()) KnackKubeEvents.ENDED.post(ScriptType.SERVER, new EndedKubeEvent(e));
        });
    }

    @Override
    public void registerEvents(final EventGroupRegistry registry) {
        registry.register(KnackKubeEvents.GROUP);
    }

    @Override
    public void registerBindings(final BindingRegistry bindings) {
        if (bindings.type() == ScriptType.SERVER) bindings.add("Knack", new KnackScript(Knack.definitions(), Knack.knacks(), Knack.running()));
    }
}
