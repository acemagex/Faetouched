package dev.acemagex.qualia.compat.kubejs;

import dev.acemagex.qualia.Qualia;
import dev.acemagex.qualia.api.QualeChangedEvent;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;
import java.util.Optional;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Qualia's KubeJS plugin, named only in {@code kubejs.plugins.txt}, which KubeJS reads only when it is loaded: no class
 * of this package is loaded without KubeJS (and {@code tools/suite.js check} keeps every KubeJS name inside it). Adds the
 * {@code Qualia} binding to server scripts, a read-only {@code Qualia} to startup and client scripts (0.6.0), and (0.4.0) the {@code QualiaEvents.entityChanged} event, posted only while
 * a script listens to it.
 */
public final class QualiaKubePlugin implements KubeJSPlugin {

    @Override
    public void init() {
        NeoForge.EVENT_BUS.addListener(QualeChangedEvent.class, e -> {
            if (QualiaKubeEvents.ENTITY_CHANGED.hasListeners()) QualiaKubeEvents.ENTITY_CHANGED.post(ScriptType.SERVER, new EntityChangedKubeEvent(e));
        });
    }

    @Override
    public void registerEvents(final EventGroupRegistry registry) {
        registry.register(QualiaKubeEvents.GROUP);
    }

    @Override
    public void registerBindings(final BindingRegistry bindings) {
        if (bindings.type() == ScriptType.SERVER) {
            bindings.add("Qualia", new QualiaScript(Qualia.core()));
        } else if (bindings.type() == ScriptType.STARTUP || bindings.type() == ScriptType.CLIENT) {
            // 0.6.0: the read-only object (suite/qualia/docs/scripts.md). KubeJS runs startup scripts inside its own
            // constructor, possibly before Qualia's, so the core is looked up at each call, not here.
            bindings.add("Qualia", new QualiaReadScript(QualiaKubePlugin::source));
        }
    }

    private static Optional<QualiaReadScript.Source> source() {
        try {
            return Optional.of(QualiaReadScript.Source.of(Qualia.core()));
        } catch (final IllegalStateException notYet) {
            return Optional.empty();
        }
    }
}
