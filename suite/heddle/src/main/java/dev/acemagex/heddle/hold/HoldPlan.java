package dev.acemagex.heddle.hold;

import dev.acemagex.heddle.api.HoldView;
import it.unimi.dsi.fastutil.longs.LongLinkedOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongPredicate;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.world.level.ChunkPos;

/**
 * Which chunks of one level the held places want forced (0.22.0): each place's own chunk, and those of its margin that
 * bring no new land. A ticking chunk makes the two rings around it full chunks as well (its ticket is of level 31, and a
 * chunk is full to level 33), so forcing a margin chunk is free of generation only if all 25 chunks around it exist.
 * The place's own chunk needs only itself to exist. Pure.
 */
final class HoldPlan {

    /** How far full chunks reach around a ticking one. */
    static final int RINGS = 2;

    private HoldPlan() {
    }

    /** In order: each hold's own chunk before its margin, so the places themselves load first. */
    static LongSet wanted(final Iterable<HoldView> holds, final LongPredicate exists) {
        final LongSet out = new LongLinkedOpenHashSet();
        for (final HoldView h : holds) {
            if (h.held() && exists.test(own(h))) out.add(own(h));
        }
        for (final HoldView h : holds) {
            if (!h.held()) continue;
            final int cx = h.at().getX() >> 4;
            final int cz = h.at().getZ() >> 4;
            for (int x = cx - h.margin(); x <= cx + h.margin(); x++) {
                for (int z = cz - h.margin(); z <= cz + h.margin(); z++) {
                    if ((x != cx || z != cz) && settled(x, z, exists)) out.add(ChunkPos.asLong(x, z));
                }
            }
        }
        return out;
    }

    static long own(final HoldView h) {
        return ChunkPos.asLong(h.at().getX() >> 4, h.at().getZ() >> 4);
    }

    /** Asks about all 25 even after a no, so every unknown one is looked up in the same round. */
    private static boolean settled(final int cx, final int cz, final LongPredicate exists) {
        boolean all = true;
        for (int x = cx - RINGS; x <= cx + RINGS; x++) {
            for (int z = cz - RINGS; z <= cz + RINGS; z++) all &= exists.test(ChunkPos.asLong(x, z));
        }
        return all;
    }
}
