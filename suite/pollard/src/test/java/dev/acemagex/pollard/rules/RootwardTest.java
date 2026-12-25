package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class RootwardTest {

    private static final BlockPos FOOT = new BlockPos(0, 0, 0);
    private static final BlockPos OTHER = new BlockPos(9, 0, 0);

    /** A wood of trees drawn by hand, each its own kind. */
    private static final class Wood implements Rootward.Grid {
        private record Log(int kind, int thick) { }

        private final Map<BlockPos, Log> logs = new HashMap<>();
        private final Map<BlockPos, Integer> leaves = new HashMap<>();
        private final Set<BlockPos> feet = new HashSet<>();
        private int asked;

        /** A trunk with four limbs at a height, thinner toward their ends, the last three blocks equally thin. */
        Wood tree(final int kind, final BlockPos foot, final int high) {
            feet.add(foot);
            for (int up = 0; up < high; up++) logs.put(foot.above(up), new Log(kind, up < 3 ? 6 : 5));
            for (final Direction out : Direction.Plane.HORIZONTAL) for (int i = 1; i <= 4; i++) logs.put(foot.above(high - 2).relative(out, i), new Log(kind, i == 1 ? 2 : 1));
            return this;
        }

        @Override
        public int leaves(final BlockPos at) {
            asked++;
            return leaves.getOrDefault(at, 0);
        }

        @Override
        public int wood(final BlockPos at, final BlockPos there) {
            asked++;
            final Log here = logs.get(at);
            return here != null && here.kind == logs.get(there).kind ? here.thick : 0;
        }

        @Override
        public boolean foot(final BlockPos at) {
            asked++;
            return feet.contains(at);
        }
    }

    @Test
    void everyPieceOfWoodFindsTheFoot() {
        final Wood wood = new Wood().tree(1, FOOT, 9);
        for (final BlockPos at : wood.logs.keySet()) assertEquals(Optional.of(FOOT), Rootward.fromWood(wood, at, new HashMap<>()), at.toShortString());
    }

    @Test
    void whatWasFoundOnceIsNotLookedForAgain() {
        final Wood wood = new Wood().tree(1, FOOT, 30);
        final Map<BlockPos, BlockPos> known = new HashMap<>();
        for (final BlockPos at : wood.logs.keySet()) assertEquals(Optional.of(FOOT), Rootward.fromWood(wood, at, known), at.toShortString());
        final int all = wood.asked;
        for (final BlockPos at : wood.logs.keySet()) Rootward.fromWood(wood, at, known);
        assertEquals(all, wood.asked, "what is known was asked for again");
        // 46 pieces: the first walks down the trunk, the others only to a piece that is known
        assertTrue(all < wood.logs.size() * 20, all + " looks for " + wood.logs.size() + " pieces");
    }

    /** Two trees of two kinds whose limbs touch, as in a dense wood: each limb keeps to its own trunk. */
    @Test
    void aLimbThatTouchesAnotherTreeKeepsToItsOwn() {
        final Wood wood = new Wood().tree(1, FOOT, 7).tree(2, OTHER, 7);
        wood.logs.put(new BlockPos(5, 5, 0), new Wood.Log(1, 1));
        assertEquals(Optional.of(FOOT), Rootward.fromWood(wood, new BlockPos(5, 5, 0), new HashMap<>()));
        assertEquals(Optional.of(FOOT), Rootward.fromWood(wood, new BlockPos(4, 5, 0), new HashMap<>()));
        // the other's limb ends at 5 as well, but for the piece put there
        assertEquals(Optional.of(OTHER), Rootward.fromWood(wood, new BlockPos(6, 5, 0), new HashMap<>()));
    }

    @Test
    void aLooseTwigIsOnNoTree() {
        final Wood wood = new Wood().tree(1, FOOT, 7);
        wood.logs.put(new BlockPos(0, 20, 0), new Wood.Log(1, 1));
        final Map<BlockPos, BlockPos> known = new HashMap<>();
        assertEquals(Optional.empty(), Rootward.fromWood(wood, new BlockPos(0, 20, 0), known));
        assertTrue(known.isEmpty());
    }

    /** Wood without end and without a foot: looked at so far and no farther. */
    @Test
    void theSearchHasAnEnd() {
        final int[] asked = {0};
        final Rootward.Grid endless = new Rootward.Grid() {
            @Override
            public int leaves(final BlockPos at) {
                return 1;
            }

            @Override
            public int wood(final BlockPos at, final BlockPos there) {
                asked[0]++;
                return 4;
            }

            @Override
            public boolean foot(final BlockPos at) {
                return false;
            }
        };
        assertEquals(Optional.empty(), Rootward.fromWood(endless, FOOT, new HashMap<>()));
        assertTrue(asked[0] <= Rootward.WOOD * 6 + 1, asked[0] + " looks");
    }

    @Test
    void leavesFindTheFootByWayOfNearerLeaves() {
        final Wood wood = new Wood().tree(1, FOOT, 7);
        // a crown on the trunk's top at 6: 4 beside the wood, less and less outward
        for (int i = 0; i < 4; i++) wood.leaves.put(new BlockPos(0, 7 + i, 0), 4 - i);
        wood.leaves.put(new BlockPos(1, 10, 0), 1);
        final Map<BlockPos, BlockPos> known = new HashMap<>();
        assertEquals(Optional.of(FOOT), Rootward.fromLeaves(wood, new BlockPos(0, 10, 0), known));
        for (int i = 0; i < 4; i++) assertEquals(FOOT, known.get(new BlockPos(0, 7 + i, 0)));
        // these have none nearer beside them than their like: they stay out of it
        wood.leaves.put(new BlockPos(20, 10, 0), 2);
        wood.leaves.put(new BlockPos(21, 10, 0), 2);
        assertEquals(Optional.empty(), Rootward.fromLeaves(wood, new BlockPos(20, 10, 0), new HashMap<>()));
    }

    /** What a leaf finds does not hang on which of the crown was asked for first: a crown cut by a map section's edge stays whole. */
    @Test
    void leavesFindTheSameTreeInWhateverOrderTheyAreAsked() {
        final Wood wood = new Wood().tree(1, FOOT, 7).tree(2, OTHER, 7);
        for (int x = 0; x <= 9; x++) for (int y = 6; y <= 9; y++) {
            final BlockPos at = new BlockPos(x, y, 0);
            if (!wood.logs.containsKey(at)) wood.leaves.put(at, Math.max(1, 5 - (y - 5) - Math.max(0, Math.min(x, 9 - x) - 4)));
        }
        final Map<BlockPos, Optional<BlockPos>> alone = new HashMap<>();
        wood.leaves.keySet().forEach(at -> alone.put(at, Rootward.fromLeaves(wood, at, new HashMap<>())));
        for (final int way : new int[] {1, -1}) {
            final Map<BlockPos, BlockPos> known = new HashMap<>();
            wood.leaves.keySet().stream().sorted((a, b) -> way * a.compareTo(b)).forEach(at -> assertEquals(alone.get(at), Rootward.fromLeaves(wood, at, known), at.toShortString()));
        }
        assertTrue(alone.values().stream().allMatch(Optional::isPresent));
    }
}
