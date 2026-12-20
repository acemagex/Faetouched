package dev.acemagex.stint.compat.kubejs;

import dev.acemagex.stint.api.StepResolvedEvent;
import dev.acemagex.stint.api.StintBegunEvent;
import dev.acemagex.stint.api.StintEndReason;
import dev.acemagex.stint.api.StintEndedEvent;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Stint's KubeJS plugin, loaded only with KubeJS (through kubejs.plugins.txt): StintEvents (begun, stepResolved,
 * completed, failed, ended; notices) and a read-only Stint object, in server scripts only. Scripts never change a
 * record: records change only through a step type, a live mechanic, Stint's clean-up or a command.
 */
public final class StintKubePlugin implements KubeJSPlugin {

    @Override
    public void init() {
        NeoForge.EVENT_BUS.addListener(StintBegunEvent.class, e -> {
            if (StintKubeEvents.BEGUN.hasListeners()) StintKubeEvents.BEGUN.post(ScriptType.SERVER, new StintKubeEvent(e));
        });
        NeoForge.EVENT_BUS.addListener(StepResolvedEvent.class, e -> {
            if (StintKubeEvents.STEP_RESOLVED.hasListeners()) StintKubeEvents.STEP_RESOLVED.post(ScriptType.SERVER, new StintKubeEvent(e));
        });
        NeoForge.EVENT_BUS.addListener(StintEndedEvent.class, e -> {
            if (e.reason() == StintEndReason.COMPLETED && StintKubeEvents.COMPLETED.hasListeners()) StintKubeEvents.COMPLETED.post(ScriptType.SERVER, new StintKubeEvent(e));
            if (e.reason() == StintEndReason.FAILED && StintKubeEvents.FAILED.hasListeners()) StintKubeEvents.FAILED.post(ScriptType.SERVER, new StintKubeEvent(e));
            if (StintKubeEvents.ENDED.hasListeners()) StintKubeEvents.ENDED.post(ScriptType.SERVER, new StintKubeEvent(e));
        });
    }

    @Override
    public void registerEvents(final EventGroupRegistry registry) {
        registry.register(StintKubeEvents.GROUP);
    }

    @Override
    public void registerBindings(final BindingRegistry bindings) {
        if (bindings.type() == ScriptType.SERVER) bindings.add("Stint", new StintScript());
    }
}
