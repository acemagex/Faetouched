package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Random;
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
        /** Leaves of another kind than the first. */
        private final Map<BlockPos, Integer> ofKind = new HashMap<>();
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
        public int wood(final BlockPos at) {
            asked++;
            final Log here = logs.get(at);
            return here == null ? 0 : here.thick;
        }

        @Override
        public boolean alike(final BlockPos one, final BlockPos other) {
            return kind(one) == kind(other);
        }

        private int kind(final BlockPos at) {
            return logs.containsKey(at) ? logs.get(at).kind : ofKind.getOrDefault(at, 1);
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
        for (final BlockPos at : wood.logs.keySet()) assertEquals(Optional.of(FOOT), Rootward.fromWood(wood, at, new Rootward.Known()), at.toShortString());
    }

    @Test
    void whatWasFoundOnceIsNotLookedForAgain() {
        final Wood wood = new Wood().tree(1, FOOT, 30);
        final Rootward.Known known = new Rootward.Known();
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
        assertEquals(Optional.of(FOOT), Rootward.fromWood(wood, new BlockPos(5, 5, 0), new Rootward.Known()));
        assertEquals(Optional.of(FOOT), Rootward.fromWood(wood, new BlockPos(4, 5, 0), new Rootward.Known()));
        // the other's limb ends at 5 as well, but for the piece put there
        assertEquals(Optional.of(OTHER), Rootward.fromWood(wood, new BlockPos(6, 5, 0), new Rootward.Known()));
    }

    @Test
    void aLooseTwigIsOnNoTree() {
        final Wood wood = new Wood().tree(1, FOOT, 7);
        wood.logs.put(new BlockPos(0, 20, 0), new Wood.Log(1, 1));
        final Rootward.Known known = new Rootward.Known();
        assertEquals(Optional.empty(), Rootward.fromWood(wood, new BlockPos(0, 20, 0), known));
        assertEquals(Optional.empty(), known.foot(new BlockPos(0, 20, 0)));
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
            public int wood(final BlockPos at) {
                asked[0]++;
                return 4;
            }

            @Override
            public boolean alike(final BlockPos one, final BlockPos other) {
                return true;
            }

            @Override
            public boolean foot(final BlockPos at) {
                return false;
            }
        };
        assertEquals(Optional.empty(), Rootward.fromWood(endless, FOOT, new Rootward.Known()));
        assertTrue(asked[0] <= Rootward.WOOD * 7, asked[0] + " looks");
    }

    @Test
    void leavesFindTheFootByWayOfNearerLeaves() {
        final Wood wood = new Wood().tree(1, FOOT, 7);
        // a crown on the trunk's top at 6: 4 beside the wood, less and less outward
        for (int i = 0; i < 4; i++) wood.leaves.put(new BlockPos(0, 7 + i, 0), 4 - i);
        wood.leaves.put(new BlockPos(1, 10, 0), 1);
        final Rootward.Known known = new Rootward.Known();
        assertEquals(Optional.of(FOOT), Rootward.fromLeaves(wood, new BlockPos(0, 10, 0), known));
        for (int i = 0; i < 4; i++) assertEquals(Optional.of(FOOT), known.foot(new BlockPos(0, 7 + i, 0)));
        // these have none nearer beside them than their like: they stay out of it
        wood.leaves.put(new BlockPos(20, 10, 0), 2);
        wood.leaves.put(new BlockPos(21, 10, 0), 2);
        assertEquals(Optional.empty(), Rootward.fromLeaves(wood, new BlockPos(20, 10, 0), new Rootward.Known()));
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
        wood.leaves.keySet().forEach(at -> alone.put(at, Rootward.fromLeaves(wood, at, new Rootward.Known())));
        for (final int way : new int[] {1, -1}) {
            final Rootward.Known known = new Rootward.Known();
            wood.leaves.keySet().stream().sorted((a, b) -> way * a.compareTo(b)).forEach(at -> assertEquals(alone.get(at), Rootward.fromLeaves(wood, at, known), at.toShortString()));
        }
        assertTrue(alone.values().stream().allMatch(Optional::isPresent));
    }

    /** Two trees of one kind that touch in many ways: whoever is asked first, each piece is of the tree it is of when asked alone. */
    @Test
    void whereTwoOfAKindTouchNoPieceChangesSides() {
        final Random random = new Random(361);
        int touching = 0;
        for (int pair = 0; pair < 300; pair++) {
            final BlockPos other = new BlockPos(3 + random.nextInt(3), 0, random.nextInt(3));
            final Wood wood = new Wood();
            for (final BlockPos foot : List.of(FOOT, other)) {
                wood.feet.add(foot);
                final int high = 6 + random.nextInt(5);
                for (int up = 0; up < high; up++) wood.logs.put(foot.above(up), new Wood.Log(1, Math.max(3, 8 - up)));
                for (int limb = 0; limb < 5; limb++) {
                    BlockPos at = foot.above(2 + random.nextInt(high - 2));
                    for (int i = 0; i < 7; i++) {
                        at = at.relative(random.nextInt(4) == 0 ? Direction.UP : Direction.from2DDataValue(random.nextInt(4)));
                        final int thick = Math.max(1, 3 - i / 2);
                        wood.logs.merge(at, new Wood.Log(1, thick), (a, b) -> a.thick >= b.thick ? a : b);
                    }
                }
            }
            final Map<BlockPos, Optional<BlockPos>> alone = new HashMap<>();
            for (final BlockPos at : wood.logs.keySet()) alone.put(at, Rootward.fromWood(wood, at, new Rootward.Known()));
            if (Rootward.fromWood(only(wood, FOOT), other, new Rootward.Known()).isPresent()) touching++;
            final List<BlockPos> order = new ArrayList<>(wood.logs.keySet());
            for (int turn = 0; turn < 6; turn++) {
                Collections.shuffle(order, random);
                final Rootward.Known known = new Rootward.Known();
                for (final BlockPos at : order) assertEquals(alone.get(at), Rootward.fromWood(wood, at, known), "pair " + pair + ", " + at.toShortString());
            }
        }
        assertTrue(touching > 100, "only " + touching + " pairs touch");
    }

    /** The same wood with one foot alone. */
    private static Wood only(final Wood wood, final BlockPos foot) {
        final Wood one = new Wood();
        one.logs.putAll(wood.logs);
        one.feet.add(foot);
        return one;
    }

    /** Wood whose soil is gone: the first piece looks at all of it, the others at nothing. */
    @Test
    void woodWithoutAFootIsLookedThroughOnce() {
        final Wood wood = new Wood().tree(1, FOOT, 30);
        wood.feet.clear();
        final Rootward.Known known = new Rootward.Known();
        assertEquals(Optional.empty(), Rootward.fromWood(wood, FOOT, known));
        final int once = wood.asked;
        for (final BlockPos at : wood.logs.keySet()) assertEquals(Optional.empty(), Rootward.fromWood(wood, at, known));
        assertEquals(once, wood.asked);
    }

    /** A crown that reaches to another kind's trunk leans with its own tree, though that trunk is right beside it. */
    @Test
    void leavesKeepToTheirOwnKind() {
        final Wood wood = new Wood().tree(1, FOOT, 7).tree(2, OTHER, 12);
        final BlockPos beside = new BlockPos(8, 5, 0);
        wood.logs.remove(beside);
        for (int x = 5; x <= 8; x++) {
            wood.logs.remove(new BlockPos(x, 5, 0));
            wood.leaves.put(new BlockPos(x, 5, 0), 9 - x);
        }
        assertEquals(Optional.of(FOOT), Rootward.fromLeaves(wood, beside, new Rootward.Known()));
        // of a kind that has neither wood nor leaves near, they go with whatever there is
        wood.ofKind.put(beside, 3);
        assertEquals(Optional.of(OTHER), Rootward.fromLeaves(wood, beside, new Rootward.Known()));
    }

    /** Dynamic Trees thins a crown from within, and what is left over stands on for a while: it goes with the nearest wood of its own kind. */
    @Test
    void aLeafThatLostWhatItHungOnGoesWithTheWoodNearby() {
        final Wood wood = new Wood().tree(1, FOOT, 7).tree(2, OTHER, 7);
        final BlockPos left = new BlockPos(1, 8, 1);
        wood.leaves.put(left, 1);
        assertEquals(Optional.of(FOOT), Rootward.fromLeaves(wood, left, new Rootward.Known()));
        final BlockPos by = OTHER.offset(1, 8, 1);
        wood.leaves.put(by, 1);
        wood.ofKind.put(by, 2);
        assertEquals(Optional.of(OTHER), Rootward.fromLeaves(wood, by, new Rootward.Known()));
        // a leaf of the first kind near the second tree alone goes with that; one beyond a crown's reach with none
        wood.ofKind.remove(by);
        assertEquals(Optional.of(OTHER), Rootward.fromLeaves(wood, by, new Rootward.Known()));
        final BlockPos far = new BlockPos(0, 7 + Rootward.CROWN, 0);
        wood.leaves.put(far, 1);
        assertEquals(Optional.empty(), Rootward.fromLeaves(wood, far, new Rootward.Known()));
    }
}
