package dev.acemagex.effluvia.compat.kubejs;

import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptType;

/** Effluvia's KubeJS plugin, loaded only with KubeJS (through kubejs.plugins.txt): the object {@code Effluvia} in server scripts. */
public final class EffluviaKubePlugin implements KubeJSPlugin {

    @Override
    public void registerBindings(final BindingRegistry bindings) {
        if (bindings.type() == ScriptType.SERVER) {
            bindings.add("Effluvia", new EffluviaScript());
        }
    }
}
