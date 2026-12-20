package dev.acemagex.heddle.api;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import org.junit.jupiter.api.Test;

/**
 * The flood fill (Heddle 0.9.0, H1): an identity from any member, across a chunk border; the size limit; an unloaded
 * chunk; the three reaches. States are strings here (the generic core), so no game is started.
 */
class BlobFillTest {

    /** A tiny world: positions to states; "ore" is a member; anything absent is stone; positions in `unloaded` are null. */
    private static Function<BlockPos, String> world(final Map<BlockPos, String> blocks, final Set<Long> unloadedChunks) {
        return p -> unloadedChunks.contains(chunk(p)) ? null : blocks.getOrDefault(p, "stone");
    }

    private static long chunk(final BlockPos p) {
        return ((long) (p.getX() >> 4) << 32) | ((p.getZ() >> 4) & 0xFFFF_FFFFL);
    }

    private static BlobFill.Result fill(final Function<BlockPos, String> w, final BlockPos start, final int max, final BlobFill.Reach reach) {
        return BlobFill.fillAny(start, w, "ore"::equals, max, reach);
    }

    /** A bent vein across the border between chunks (15, *) and (16, *) on x. */
    private static Map<BlockPos, String> vein() {
        final Map<BlockPos, String> m = new HashMap<>();
        for (final BlockPos p : List.of(new BlockPos(14, 40, 3), new BlockPos(15, 40, 3), new BlockPos(16, 40, 3), new BlockPos(17, 40, 3),
                new BlockPos(17, 41, 3), new BlockPos(17, 41, 4), new BlockPos(15, 39, 3))) m.put(p, "ore");
        return m;
    }

    @Test
    void anyMemberGivesTheSameBlobAndIdentityAcrossAChunkBorder() {
        final Function<BlockPos, String> w = world(vein(), Set.of());
        List<BlockPos> first = null;
        for (final BlockPos start : vein().keySet()) {
            final BlobFill.Result r = fill(w, start, 64, BlobFill.Reach.FACES);
            final BlobFill.Result.Complete c = assertInstanceOf(BlobFill.Result.Complete.class, r, "from " + start);
            if (first == null) first = c.members();
            assertEquals(first, c.members(), "the same members, in the same order, from " + start);
        }
        assertEquals(7, first.size());
        assertEquals(new BlockPos(15, 39, 3), first.get(0), "the lowest member, by y then x then z, is the identity");
        assertEquals(new BlockPos(15, 39, 3), BlobFill.lowest(vein().keySet()));
        assertTrue(first.stream().anyMatch(p -> p.getX() == 15) && first.stream().anyMatch(p -> p.getX() == 16), "it crosses the chunk border");
    }

    @Test
    void lowestFirstBreaksTiesByXThenZ() {
        assertEquals(new BlockPos(-3, 5, 9), BlobFill.lowest(List.of(new BlockPos(2, 5, 0), new BlockPos(-3, 5, 9), new BlockPos(-3, 5, 10), new BlockPos(0, 6, -50))));
    }

    @Test
    void theLimitIsInclusive() {
        final Function<BlockPos, String> w = world(vein(), Set.of());
        assertInstanceOf(BlobFill.Result.Complete.class, fill(w, new BlockPos(14, 40, 3), 7, BlobFill.Reach.FACES), "exactly at the limit");
        assertEquals(new BlobFill.Result.TooLarge(6), fill(w, new BlockPos(14, 40, 3), 6, BlobFill.Reach.FACES), "one over it");
    }

    @Test
    void anUnloadedChunkStopsTheFill() {
        final Function<BlockPos, String> w = world(vein(), Set.of(chunk(new BlockPos(16, 0, 3))));
        final BlobFill.Result r = fill(w, new BlockPos(14, 40, 3), 64, BlobFill.Reach.FACES);
        final BlobFill.Result.Unloaded u = assertInstanceOf(BlobFill.Result.Unloaded.class, r);
        assertEquals(1, u.at().getX() >> 4, "the position it stopped at is in the unloaded chunk");
        assertInstanceOf(BlobFill.Result.Unloaded.class, fill(w, new BlockPos(16, 40, 3), 64, BlobFill.Reach.FACES), "a start in it too");
    }

    @Test
    void aNonMemberStartIsNotAMember() {
        assertInstanceOf(BlobFill.Result.NotAMember.class, fill(world(vein(), Set.of()), new BlockPos(0, 0, 0), 64, BlobFill.Reach.FACES));
    }

    @Test
    void reachDecidesWhatJoins() {
        final Map<BlockPos, String> m = new HashMap<>();
        m.put(new BlockPos(0, 0, 0), "ore");
        m.put(new BlockPos(1, 1, 0), "ore");     // an edge away
        m.put(new BlockPos(2, 2, 1), "ore");     // a corner away from the second
        final Function<BlockPos, String> w = world(m, Set.of());
        final BlockPos o = BlockPos.ZERO;
        assertEquals(1, ((BlobFill.Result.Complete) fill(w, o, 64, BlobFill.Reach.FACES)).members().size());
        assertEquals(2, ((BlobFill.Result.Complete) fill(w, o, 64, BlobFill.Reach.EDGES)).members().size());
        assertEquals(3, ((BlobFill.Result.Complete) fill(w, o, 64, BlobFill.Reach.CORNERS)).members().size());
    }

    @Test
    void aLimitBelowOneIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> fill(world(vein(), Set.of()), BlockPos.ZERO, 0, BlobFill.Reach.FACES));
    }
}
