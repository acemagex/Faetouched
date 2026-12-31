package lobbydoor;

import java.lang.reflect.Method;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.ModList;

/** What two mods of the pack need beside the lobby. Asked by name, since the small run has neither. */
final class OtherMods {
    private OtherMods() {}

    /**
     * SpectreLib (inside Comforts) keeps the settings a server sent in one place for the whole game. The save would go on with the
     * lobby's, and its player's arrival fails. They are let go when a save is chosen: the lobby is nearly over, and what the
     * save's own server says waits until the crossing.
     */
    static void forgetTheLobbysSettings() throws ReflectiveOperationException {
        if (!ModList.get().isLoaded("spectrelib")) return;
        for (Object c : spectre()) c.getClass().getMethod("clearServerConfigData").invoke(c);
    }

    static void settings(List<String> o) {
        if (!ModList.get().isLoaded("spectrelib")) return;
        try {
            for (Object c : spectre()) {
                Object data = c.getClass().getMethod("getActiveConfigData").invoke(c);
                o.add("config spectrelib " + c.getClass().getMethod("getFileName").invoke(c) + " = " + (data == null ? "none" : ((com.electronwill.nightconfig.core.UnmodifiableConfig) data).valueMap()));
            }
        } catch (ReflectiveOperationException e) { throw new IllegalStateException(e); }
    }

    private static List<?> spectre() throws ReflectiveOperationException {
        Class<?> t = Class.forName("com.illusivesoulworks.spectrelib.config.SpectreConfigTracker");
        Map<?, ?> byMod = (Map<?, ?>) t.getMethod("getConfigsByMod").invoke(t.getField("INSTANCE").get(null));
        return byMod.values().stream().flatMap(m -> ((Map<?, ?>) m).values().stream()).flatMap(s -> ((Set<?>) s).stream()).toList();
    }

    /** Iris. Answers whether a shader pack is in use afterwards. */
    static boolean shaders(boolean on) throws ReflectiveOperationException {
        Class<?> api = Class.forName("net.irisshaders.iris.api.v0.IrisApi");
        Object iris = api.getMethod("getInstance").invoke(null);
        Method set = Class.forName("net.irisshaders.iris.api.v0.IrisApiConfig").getMethod("setShadersEnabledAndApply", boolean.class);
        set.invoke(api.getMethod("getConfig").invoke(iris), on);
        return (Boolean) api.getMethod("isShaderPackInUse").invoke(iris);
    }
}
