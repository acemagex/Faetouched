package dev.acemagex.heddle.compat.kubejs;

import com.mojang.logging.LogUtils;
import dev.acemagex.heddle.script.ScriptHost;
import dev.acemagex.heddle.script.ScriptMedium;
import dev.acemagex.heddle.script.ScriptRules;
import dev.acemagex.heddle.script.ScriptTypes;
import dev.latvian.mods.kubejs.event.EventGroupRegistry;
import dev.latvian.mods.kubejs.plugin.KubeJSPlugin;
import dev.latvian.mods.kubejs.script.BindingRegistry;
import dev.latvian.mods.kubejs.script.ScriptManager;
import dev.latvian.mods.kubejs.script.ScriptType;
import org.slf4j.Logger;

/**
 * Heddle's KubeJS plugin, named only in {@code kubejs.plugins.txt}, which KubeJS reads only when it is loaded: no class
 * of this package is loaded without KubeJS (and {@code tools/suite.js check} keeps every KubeJS name inside it).
 *
 * <p>Each time KubeJS has loaded the server scripts ({@link #afterScriptsLoaded}: at startup, on {@code /reload}, on
 * {@code /kubejs reload server-scripts}; some routes load them twice, and the last load wins), it posts
 * {@code HeddleEvents.registerTypes} and {@code HeddleEvents.medium} and hands what the scripts gave to Heddle's core,
 * replacing the previous load's whole.
 */
public final class HeddleKubePlugin implements KubeJSPlugin {

    private static final Logger LOG = LogUtils.getLogger();

    @Override
    public void registerEvents(final EventGroupRegistry registry) {
        registry.register(HeddleKubeEvents.GROUP);
    }

    /** The {@code Heddle} binding in server scripts: build a context and evaluate a rule read from data (0.4.0). */
    @Override
    public void registerBindings(final BindingRegistry bindings) {
        if (bindings.type() == ScriptType.SERVER) bindings.add("Heddle", new ScriptRules());
    }

    @Override
    public void afterScriptsLoaded(final ScriptManager manager) {
        if (manager.scriptType != ScriptType.SERVER) return;
        final ScriptTypes types = ScriptHost.newTypes();
        try {
            HeddleKubeEvents.REGISTER_TYPES.post(ScriptType.SERVER, new RegisterTypesKubeEvent(types));
        } catch (final RuntimeException e) {
            LOG.error("Heddle: HeddleEvents.registerTypes failed; the types registered before the failure are kept", e);
        }
        ScriptHost.install(types);
        final ScriptMedium medium = ScriptHost.newMedium();
        try {
            HeddleKubeEvents.MEDIUM.post(ScriptType.SERVER, new MediumKubeEvent(medium));
        } catch (final RuntimeException e) {
            LOG.error("Heddle: HeddleEvents.medium failed", e);
        }
        ScriptHost.install(medium);
    }
}
