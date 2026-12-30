package dev.acemagex.tendon.client;

import java.util.List;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.config.ModConfigs;

/**
 * Whether NeoForge's own server settings can be read. The game asks them whether a creature is on a ladder, and once a world is left
 * they are gone, though another mod may still draw that world (JuxtUI's picture for the title screen). Internal.
 */
final class ServerSettings {

    private ServerSettings() {
    }

    static boolean there() {
        return there(ModConfigs.getModConfigs("neoforge"));
    }

    static boolean there(final List<ModConfig> settings) {
        for (final ModConfig c : settings) if (c.getType() == ModConfig.Type.SERVER && c.getLoadedConfig() == null) return false;
        return true;
    }
}
