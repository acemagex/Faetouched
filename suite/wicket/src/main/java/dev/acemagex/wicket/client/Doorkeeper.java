package dev.acemagex.wicket.client;

import com.mojang.logging.LogUtils;
import dev.acemagex.wicket.room.Building;
import dev.acemagex.wicket.room.Frame;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.piston.PistonStructureResolver;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.level.ExplosionEvent;
import net.neoforged.neoforge.event.level.PistonEvent;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import org.slf4j.Logger;

/**
 * Keeps the castle's door whole in the world in which the castle is built on, and nothing else there. What has a name of its own is
 * refused before it happens, so that nothing drops and nothing flickers. Whatever comes another way, a command or a mod that builds,
 * is put right again within the tick.
 */
final class Doorkeeper {

    private static final Logger LOG = LogUtils.getLogger();
    private static final Component STAYS = Component.translatable("wicket.works.door");

    /** That world while it is open, and its door. */
    private static volatile MinecraftServer world;
    private static volatile Frame door = new Frame(Map.of());

    private Doorkeeper() {
    }

    /** @param isOne whether the castle is built on in a world */
    static void listen(final Predicate<MinecraftServer> isOne) {
        NeoForge.EVENT_BUS.addListener(ServerAboutToStartEvent.class, e -> {
            if (!isOne.test(e.getServer())) return;
            try {
                door = Building.door();
                world = e.getServer();
            } catch (final IOException | RuntimeException x) {
                LOG.error("Wicket: the castle's door could not be read, so nothing keeps it whole in this world", x);
            }
        });
        NeoForge.EVENT_BUS.addListener(ServerStoppedEvent.class, e -> {
            if (e.getServer() == world) world = null;
        });
        NeoForge.EVENT_BUS.addListener(LevelTickEvent.Post.class, e -> {
            if (e.getLevel() instanceof ServerLevel l && mend(l) > 0) l.players().forEach(Doorkeeper::tell);
        });
        // both sides ask: the game takes the block away before its server answers
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.LeftClickBlock.class, e -> {
            if (!keeps(e.getLevel()) || !door.has(e.getPos())) return;
            e.setCanceled(true);
            if (e.getLevel().isClientSide) tell(e.getEntity());
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.BreakEvent.class, e -> {
            if (keeps(e.getLevel()) && door.has(e.getPos())) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener(BlockEvent.EntityPlaceEvent.class, e -> {
            if (!keeps(e.getLevel())) return;
            final List<BlockSnapshot> all = e instanceof BlockEvent.EntityMultiPlaceEvent m ? m.getReplacedBlockSnapshots() : List.of(e.getBlockSnapshot());
            if (all.stream().noneMatch(b -> door.has(b.getPos()))) return;
            e.setCanceled(true);
            if (e.getEntity() instanceof Player p) tell(p);
        });
        NeoForge.EVENT_BUS.addListener(ExplosionEvent.Detonate.class, e -> {
            if (keeps(e.getLevel())) e.getAffectedBlocks().removeIf(door::has);
        });
        NeoForge.EVENT_BUS.addListener(PistonEvent.Pre.class, e -> {
            if (keeps(e.getLevel()) && reaches(e)) e.setCanceled(true);
        });
        // a painting on the wall behind the door, a boat or a creature set down in it
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent.class, e -> {
            final Entity n = e.getEntity();
            if (e.loadedFromDisk() || n instanceof Player || n instanceof ItemEntity || n instanceof Projectile) return;
            if (keeps(e.getLevel()) && door.isOpen(n.blockPosition())) e.setCanceled(true);
        });
    }

    /** Puts the door right, if this is its world. */
    static int mend(final ServerLevel l) {
        return keeps(l) ? door.mend(l) : 0;
    }

    /** Whether this is the door's world, as the game's server has it or as its player sees it. */
    private static boolean keeps(final LevelAccessor l) {
        final MinecraftServer w = world;
        if (w == null || !(l instanceof Level there) || there.dimension() != Level.OVERWORLD) return false;
        return there instanceof ServerLevel s ? s.getServer() == w : Minecraft.getInstance().getSingleplayerServer() == w;
    }

    /** Whether a piston would push or pull one of the door's stones, or anything into the opening, its own head too. */
    private static boolean reaches(final PistonEvent.Pre e) {
        if (door.has(e.getFaceOffsetPos())) return true;
        final PistonStructureResolver s = e.getStructureHelper();
        return s != null && s.resolve() && Stream.concat(s.getToPush().stream(), s.getToDestroy().stream()).anyMatch(p -> door.has(p) || door.has(p.relative(s.getPushDirection())));
    }

    private static void tell(final Player p) {
        p.displayClientMessage(STAYS, true);
    }
}
