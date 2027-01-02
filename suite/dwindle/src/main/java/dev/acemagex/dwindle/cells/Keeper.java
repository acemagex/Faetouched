package dev.acemagex.dwindle.cells;

import com.mojang.logging.LogUtils;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Objects;
import java.util.Properties;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Who keeps what a real block in the world has of its item, such as its grade: Qualia where it is installed, else nobody, and then a real
 * block has nothing. Its class here is named only in {@code META-INF/dwindle/common-hooks.properties} and loaded by that name, so nothing
 * else needs Qualia.
 */
public interface Keeper {

    /**
     * What the real block there has of its own goes onto its item, and the block has it no more.
     *
     * @param onto one plain item of that block
     */
    default void lifts(final ServerLevel level, final BlockPos pos, final ItemStack onto) {
    }

    /** The real block that stands there has from now on what its item has, and nothing else. */
    default void lays(final ServerLevel level, final BlockPos pos, final ItemStack from) {
    }

    /**
     * What a broken block that was this item leaves, as its drop table would have it.
     *
     * @param drop the plain item that it drops
     */
    default void gives(final BlockState broken, final ItemStack was, final ItemStack drop) {
    }

    /** What there is to say of an item, a line for each. */
    default List<Component> lines(final Level level, final ItemStack of) {
        return List.of();
    }

    /** The one there is. */
    static Keeper now() {
        return Found.keeper;
    }

    /**
     * Once, while the game starts.
     *
     * @param loaded whether a mod is installed, by its ID
     */
    static void find(final Predicate<String> loaded) {
        if (!loaded.test(Found.QUALIA)) return;
        final ClassLoader of = Keeper.class.getClassLoader();
        try (InputStream in = of.getResourceAsStream(Found.FILE)) {
            final Properties hooks = new Properties();
            hooks.load(Objects.requireNonNull(in, Found.FILE));
            Found.keeper = (Keeper) Class.forName(hooks.getProperty(Found.QUALIA), true, of).getDeclaredConstructor().newInstance();
        } catch (final IOException | ReflectiveOperationException | LinkageError | RuntimeException e) {
            LogUtils.getLogger().error("Dwindle: what knows Qualia can't be loaded; a graded block that is carved becomes a plain one", e);
        }
    }

    /** Holds it. */
    final class Found {
        private static final String FILE = "META-INF/dwindle/common-hooks.properties";
        private static final String QUALIA = "qualia";
        private static volatile Keeper keeper = new Keeper() { };

        private Found() {
        }
    }
}
