package dev.acemagex.pollard.log;

import com.dtteam.dynamictrees.entity.FallingTreeEntity;
import dev.acemagex.pollard.rules.Timber;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;

/**
 * From a falling tree to a lying log. The falling tree is Dynamic Trees' own; it carries what it is to leave behind, saved
 * with it, and once it is down the log lies in its place. Server thread.
 */
public final class Landing {

    private static final String LEAVES = "pollard:log";
    /** How many blocks it may come to lie higher than it fell, over what is in its way. */
    private static final int RISE = 2;

    private Landing() {
    }

    /** Has a tree that begins to fall leave this log. */
    public static void leaves(final FallingTreeEntity tree, final Timber timber) {
        tree.getPersistentData().put(LEAVES, timber.write());
    }

    public static void down(final EntityLeaveLevelEvent event) {
        // a chunk that unloads takes its falling tree along, and brings it back
        if (!(event.getEntity() instanceof FallingTreeEntity tree) || !(event.getLevel() instanceof ServerLevel level) || tree.getRemovalReason() != Entity.RemovalReason.KILLED) return;
        final CompoundTag kept = tree.getPersistentData();
        if (!kept.contains(LEAVES, Tag.TAG_COMPOUND)) return;
        Timber.read(kept.getCompound(LEAVES)).ifPresent(timber -> {
            // it turned about the edge of its foot, and with roots under it lies that much farther out
            final double out = timber.radius(0) / 16.0 + tree.getDestroyData().getRelativeCutPos().getY();
            final Vec3 at = tree.position().relative(timber.toward(), out);
            if (!lay(level, timber, at)) Logs.drop(level, timber, timber.wood(), at, ItemStack.EMPTY);
        });
    }

    /** Lays it flat as near as may be to where it came down: on top of what is in its way, else drawn back the way it came. False when there is no room for it. */
    public static boolean lay(final ServerLevel level, final Timber timber, final Vec3 at) {
        final FelledLog log = Logs.FELLED_LOG.get().create(level);
        if (log == null) return false;
        log.timber(timber);
        for (int back = 0; back <= timber.length(); back++) {
            for (int up = 0; up <= RISE; up++) {
                log.setPos(at.relative(timber.toward(), -back).add(0, up, 0));
                if (log.fits()) return level.addFreshEntity(log);
            }
        }
        return false;
    }
}
