package dev.acemagex.tendon.client;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.InMemoryCommentedFormat;
import java.lang.reflect.Field;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.IConfigSpec;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForgeConfig;
import org.junit.jupiter.api.Test;

/**
 * With NeoForge's own settings, as they are loaded and unloaded: the question says no exactly when the game's look for a ladder throws.
 * That {@link Creatures#fit} asks it, only a game shows.
 */
class ServerSettingsTest {

    @Test
    void theyAreThereWhileALadderCanBeAskedAfter() throws Exception {
        final Field f = NeoForgeConfig.class.getDeclaredField("serverSpec");
        f.setAccessible(true);
        final ModConfigSpec spec = (ModConfigSpec) f.get(null);
        final ModConfig client = config(ModConfig.Type.CLIENT, spec); // never loaded: not asked about
        final ModConfig server = config(ModConfig.Type.SERVER, spec);
        final List<ModConfig> all = List.of(client, server);
        for (int world = 0; world < 2; world++) {
            assertFalse(ServerSettings.there(all));
            assertThrows(IllegalStateException.class, NeoForgeConfig.SERVER.fullBoundingBoxLadders::get);
            loads(server, spec, true);
            assertTrue(ServerSettings.there(all));
            assertFalse(NeoForgeConfig.SERVER.fullBoundingBoxLadders.get());
            loads(server, spec, false);
        }
    }

    private static ModConfig config(final ModConfig.Type type, final IConfigSpec spec) throws Exception {
        final var make = ModConfig.class.getDeclaredConstructor(ModConfig.Type.class, IConfigSpec.class, ModContainer.class, String.class, ReentrantLock.class);
        make.setAccessible(true);
        return make.newInstance(type, spec, null, "neoforge.toml", new ReentrantLock());
    }

    /** What {@code ModConfig.setConfig} does, but for telling the mod. As a server stops, the values kept from the file go first. */
    private static void loads(final ModConfig config, final ModConfigSpec spec, final boolean on) throws Exception {
        final Class<?> type = Class.forName("net.neoforged.fml.config.LoadedConfig");
        if (!on) spec.resetCaches(ModConfigSpec.RestartType.WORLD);
        Object loaded = null;
        if (on) {
            final CommentedConfig values = CommentedConfig.of(LinkedHashMap::new, InMemoryCommentedFormat.defaultInstance());
            spec.correct(values);
            final var make = type.getDeclaredConstructor(CommentedConfig.class, Path.class, ModConfig.class);
            make.setAccessible(true);
            loaded = make.newInstance(values, null, config);
        }
        final Field f = ModConfig.class.getDeclaredField("loadedConfig");
        f.setAccessible(true);
        f.set(config, loaded);
        spec.acceptConfig((IConfigSpec.ILoadedConfig) loaded);
    }
}
