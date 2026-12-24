package dev.acemagex.snag.client;

import dev.acemagex.snag.judge.Names;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.IModFileInfo;
import net.neoforged.neoforgespi.language.IModInfo;
import net.neoforged.neoforgespi.locating.IModFile;

/** The mods of the running game. The game puts each mod file into a Java module, and a file can bring others along. */
final class ModNames implements Names {

    private static final Set<String> GAME = Set.of("minecraft", "neoforge");
    private static final String SCRIPTS = "kubejs";
    private static final String SCRIPT_ENGINE = "rhino";
    private static final String SCRIPTS_NAME = "A script of this pack (KubeJS)";

    private final Map<String, String> modOfModule = new HashMap<>();
    private final Map<String, String> names = new HashMap<>();
    private final Map<String, String> parents = new HashMap<>();

    ModNames(final ModList mods) {
        for (final IModFileInfo file : mods.getModFiles()) {
            if (file.getMods().isEmpty()) continue;
            final String first = file.getMods().getFirst().getModId();
            if (!GAME.contains(first)) modOfModule.put(file.moduleName(), first);
            for (final IModInfo mod : file.getMods()) {
                if (GAME.contains(mod.getModId())) continue;
                names.put(mod.getModId(), mod.getDisplayName());
                final IModFile parent = file.getFile().getDiscoveryAttributes().parent();
                if (parent != null && !parent.getModInfos().isEmpty()) parents.put(mod.getModId(), parent.getModInfos().getFirst().getModId());
            }
        }
        // KubeJS has its scripts run by another mod. To a player both are "the scripts".
        if (names.replace(SCRIPTS, SCRIPTS_NAME) != null) modOfModule.replace(SCRIPT_ENGINE, SCRIPTS);
    }

    @Override
    public String modOf(final String module) {
        return module == null ? null : modOfModule.get(module);
    }

    @Override
    public boolean isMod(final String id) {
        return names.containsKey(id);
    }

    @Override
    public String nameOf(final String mod) {
        return names.getOrDefault(mod, mod);
    }

    @Override
    public String broughtBy(final String mod) {
        return parents.get(mod);
    }
}
