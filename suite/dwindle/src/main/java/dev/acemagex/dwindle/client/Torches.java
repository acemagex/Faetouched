package dev.acemagex.dwindle.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.dwindle.cells.Spot;
import dev.acemagex.dwindle.cells.TinyBlockEntity;
import dev.acemagex.dwindle.cells.TinyCells;
import dev.acemagex.dwindle.rules.Flood;
import java.io.IOException;
import java.io.InputStream;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Properties;
import java.util.function.ToIntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;

/**
 * Who carries a light among tiny blocks, and in which one (docs/tiny-light.md). The game itself gives none to a torch in a hand: what
 * does is another mod, reached through a hook that {@code META-INF/dwindle/hooks.properties} names, and it knows real blocks only.
 */
final class Torches {

    private static final Logger LOG = LogUtils.getLogger();
    private static final String HOOKS = "META-INF/dwindle/hooks.properties";
    /** A tiny block's place, and its light in the lowest bits. */
    private static final int LEVEL = 4;

    /** How strongly a creature or a thing shines, 0 to 15; null where nothing knows. */
    @Nullable
    private static ToIntFunction<Entity> shines;
    /** By the real block: read by the threads that build the terrain, so never changed but put anew. */
    private static volatile Map<BlockPos, int[]> here = Map.of();

    private Torches() {
    }

    static void register(final IEventBus game) {
        shines = hook();
        if (shines != null) game.addListener(ClientTickEvent.Post.class, e -> look(Minecraft.getInstance()));
    }

    @Nullable
    private static ToIntFunction<Entity> hook() {
        final Properties p = new Properties();
        try (InputStream in = Torches.class.getClassLoader().getResourceAsStream(HOOKS)) {
            if (in != null) p.load(in);
        } catch (final IOException | RuntimeException e) {
            LOG.error("Dwindle: reading {} failed; a torch in the hand lights no tiny room", HOOKS, e);
        }
        for (final String mod : p.stringPropertyNames()) {
            if (!ModList.get().isLoaded(mod)) continue;
            try {
                @SuppressWarnings("unchecked")
                final ToIntFunction<Entity> out = (ToIntFunction<Entity>) Class.forName(p.getProperty(mod), true, Torches.class.getClassLoader()).getDeclaredConstructor().newInstance();
                return out;
            } catch (final ReflectiveOperationException | LinkageError | RuntimeException e) {
                LOG.error("Dwindle: the {} hook did not load; a torch in the hand lights no tiny room", mod, e);
            }
        }
        return null;
    }

    private static void look(final Minecraft mc) {
        final Map<BlockPos, int[]> now = new HashMap<>();
        if (mc.level != null && shines != null) {
            try {
                for (final Entity who : mc.level.entitiesForRendering()) {
                    final int light = shines.applyAsInt(who);
                    if (light <= 0) continue;
                    final Vec3 at = who.getEyePosition();
                    final BlockPos pos = BlockPos.containing(at);
                    if (!mc.level.getBlockState(pos).is(TinyBlockEntity.BLOCK.get())) continue;
                    now.merge(pos, new int[] {cell(at, pos) << LEVEL | Math.min(light, Flood.MOST)}, Torches::both);
                }
            } catch (final LinkageError | RuntimeException e) {
                LOG.error("Dwindle: a torch in the hand lights no tiny room from now on", e);
                shines = null;
                now.clear();
            }
        }
        final Map<BlockPos, int[]> before = here;
        if (now.isEmpty() && before.isEmpty()) return;
        here = now;
        if (mc.level == null) return;
        now.forEach((pos, lights) -> {
            if (!Arrays.equals(lights, before.get(pos))) anew(mc, pos);
        });
        before.keySet().forEach(pos -> {
            if (!now.containsKey(pos)) anew(mc, pos);
        });
    }

    private static int[] both(final int[] one, final int[] other) {
        final int[] out = Arrays.copyOf(one, one.length + other.length);
        System.arraycopy(other, 0, out, one.length, other.length);
        Arrays.sort(out);
        return out;
    }

    private static int cell(final Vec3 at, final BlockPos pos) {
        return Spot.whole(in(at.x - pos.getX()), in(at.y - pos.getY()), in(at.z - pos.getZ()));
    }

    private static int in(final double share) {
        return Mth.clamp(Mth.floor(share * TinyCells.SIDE), 0, TinyCells.SIDE - 1);
    }

    /** It reaches into the tiny blocks beside it. */
    private static void anew(final Minecraft mc, final BlockPos pos) {
        mc.levelRenderer.setBlocksDirty(pos.getX() - 1, pos.getY() - 1, pos.getZ() - 1, pos.getX() + 1, pos.getY() + 1, pos.getZ() + 1);
    }

    /** The lights carried in a real block of tiny ones, or null. */
    static int @Nullable [] in(final BlockPos pos) {
        return here.get(pos);
    }

    static void tell(final int[] carried, final int cube, final Flood.Around around) {
        for (final int c : carried) around.torch(cube, c >> LEVEL, c & Flood.MOST);
    }
}
