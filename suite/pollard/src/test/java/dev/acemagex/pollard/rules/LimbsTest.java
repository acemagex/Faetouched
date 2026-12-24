package dev.acemagex.pollard.rules;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.junit.jupiter.api.Test;

class LimbsTest {

    private static final Predicate<BlockPos> CLEAR = p -> false;

    /** A tree set down block by block, each joined to its neighbours as Dynamic Trees joins them. */
    private static final class Tree {
        private final List<BlockPos> places = new ArrayList<>();
        private final List<Integer> radii = new ArrayList<>();

        Tree block(final int x, final int y, final int z, final int radius) {
            places.add(new BlockPos(x, y, z));
            radii.add(radius);
            return this;
        }

        Tree trunk(final int radius, final int height) {
            for (int y = 0; y < height; y++) block(0, y, 0, radius);
            return this;
        }

        Tree limb(final int up, final Direction out, final int length, final int radius) {
            for (int i = 1; i <= length; i++) block(out.getStepX() * i, up, out.getStepZ() * i, radius);
            return this;
        }

        Limbs limbs() {
            final Set<BlockPos> all = new HashSet<>(places);
            final List<Limbs.Wood> wood = new ArrayList<>();
            for (int i = 0; i < places.size(); i++) {
                int joins = 0;
                for (final Direction d : Direction.values()) if (all.contains(places.get(i).relative(d))) joins |= 1 << d.get3DDataValue();
                wood.add(new Limbs.Wood(places.get(i), radii.get(i), joins));
            }
            return new Limbs(wood);
        }

        /** Where the blocks stand that break when it falls this way. */
        Set<BlockPos> broken(final Direction toward, final Predicate<BlockPos> solid) {
            final Set<BlockPos> out = new HashSet<>();
            limbs().broken(toward, solid).stream().forEach(i -> out.add(places.get(i)));
            return out;
        }
    }

    private static Tree cross() {
        final Tree tree = new Tree().trunk(8, 6);
        for (final Direction out : Direction.Plane.HORIZONTAL) tree.limb(3, out, 2, 3);
        return tree;
    }

    private static Set<BlockPos> arm(final int up, final Direction out, final int length) {
        final Set<BlockPos> set = new HashSet<>();
        for (int i = 1; i <= length; i++) set.add(new BlockPos(0, up, 0).relative(out, i));
        return set;
    }

    @Test
    void onlyTheLimbItFallsOnBreaks() {
        for (final Direction toward : Direction.Plane.HORIZONTAL) {
            assertEquals(arm(3, toward, 2), cross().broken(toward, CLEAR), "falling " + toward);
        }
    }

    @Test
    void aBareTrunkBreaksNothing() {
        final Tree bare = new Tree().trunk(6, 9);
        assertEquals(Set.of(), bare.broken(Direction.EAST, p -> true));
        assertEquals(9, bare.limbs().stem().size());
    }

    @Test
    void aSideLimbBreaksWhereItsTipIsInStone() {
        // falling north, a tip two to the east and three up comes to lie two east and three north
        final Predicate<BlockPos> stone = Set.of(new BlockPos(2, 0, -3))::contains;
        final Set<BlockPos> both = new HashSet<>(arm(3, Direction.NORTH, 2));
        both.addAll(arm(3, Direction.EAST, 2));
        assertEquals(both, cross().broken(Direction.NORTH, stone));
        // stone where the middle of the limb comes to lie, or above its tip, leaves it whole
        assertEquals(arm(3, Direction.NORTH, 2), cross().broken(Direction.NORTH, Set.of(new BlockPos(1, 0, -3), new BlockPos(2, 1, -3))::contains));
    }

    @Test
    void theLimbOnTopStaysWhateverItEndsIn() {
        final Set<BlockPos> all = cross().broken(Direction.NORTH, p -> true);
        assertTrue(java.util.Collections.disjoint(all, arm(3, Direction.SOUTH, 2)), "the upper limb broke: " + all);
        assertEquals(6, all.size());
    }

    @Test
    void aLimbOnTheDiagonalIsUnderBothFalls() {
        final Tree tree = new Tree().trunk(8, 5).block(1, 2, 0, 2).block(1, 2, -1, 2).block(2, 2, -1, 2).block(2, 2, -2, 2);
        final Limbs.Limb limb = tree.limbs().limbs().get(0);
        assertEquals(1.5, limb.east());
        assertEquals(-1, limb.south());
        final Limbs.Limb even = new Limbs.Limb(List.of(0), List.of(), 1, -1);
        assertEquals(Limbs.Side.UNDER, even.side(Direction.NORTH));
        assertEquals(Limbs.Side.UNDER, even.side(Direction.EAST));
        assertEquals(Limbs.Side.ABOVE, even.side(Direction.SOUTH));
        assertEquals(Limbs.Side.ABOVE, even.side(Direction.WEST));
        final Limbs.Limb past = new Limbs.Limb(List.of(0), List.of(), 1, -0.99);
        assertEquals(Limbs.Side.BESIDE, past.side(Direction.NORTH));
        assertEquals(Limbs.Side.UNDER, past.side(Direction.EAST));
    }

    @Test
    void aLimbGoesAsAWholeWithItsTwigs() {
        // out to the north, with a twig that turns back south above the trunk's side
        final Tree tree = new Tree().trunk(8, 6).limb(2, Direction.NORTH, 3, 4).block(1, 2, -2, 1).block(1, 3, -2, 1).block(1, 3, -1, 1);
        final Limbs limbs = tree.limbs();
        assertEquals(1, limbs.limbs().size());
        assertEquals(6, limbs.limbs().get(0).blocks().size());
        assertEquals(Set.of(new BlockPos(0, 2, -3), new BlockPos(1, 3, -1)), Set.copyOf(limbs.limbs().get(0).tips()));
        assertEquals(6, tree.broken(Direction.NORTH, CLEAR).size());
    }

    @Test
    void theStemFollowsATrunkThatBends() {
        // thin wood straight up, and the trunk itself a block to the east and on up
        final Tree tree = new Tree().trunk(8, 3).block(0, 3, 0, 2).block(0, 4, 0, 2).block(1, 2, 0, 7).block(1, 3, 0, 7).block(1, 4, 0, 7);
        final Limbs limbs = tree.limbs();
        assertEquals(List.of(0, 1, 2, 5, 6, 7), limbs.stem());
        assertEquals(1, limbs.limbs().size());
        assertEquals(Set.of(), tree.broken(Direction.EAST, CLEAR));
        // an arm that is much thinner than the trunk is a limb, though it is thicker than what goes on up
        final Tree arm = new Tree().trunk(8, 3).block(0, 3, 0, 2).block(1, 2, 0, 6).block(2, 2, 0, 6);
        assertEquals(List.of(0, 1, 2, 3), arm.limbs().stem());
        assertEquals(arm(2, Direction.EAST, 2), arm.broken(Direction.EAST, CLEAR));
    }

    /** What grows out at the very top is as much a limb as what grows out below it. */
    @Test
    void aLimbAtTheTopBreaksAsWell() {
        final Tree crown = new Tree().trunk(8, 4);
        for (final Direction out : Direction.Plane.HORIZONTAL) crown.limb(3, out, 2, 4);
        for (final Direction toward : Direction.Plane.HORIZONTAL) assertEquals(arm(3, toward, 2), crown.broken(toward, CLEAR), "falling " + toward);
        assertEquals(4, crown.limbs().stem().size());
        // the only wood at the top, as thick as the trunk
        final Tree crook = new Tree().trunk(8, 4).limb(3, Direction.WEST, 2, 8);
        assertEquals(arm(3, Direction.WEST, 2), crook.broken(Direction.WEST, CLEAR));
        assertEquals(Set.of(), crook.broken(Direction.EAST, CLEAR));
        // a fork of two that both turn up: neither is the trunk
        final Tree fork = new Tree().trunk(8, 4).limb(3, Direction.NORTH, 1, 5).block(0, 4, -1, 5).limb(3, Direction.SOUTH, 1, 5).block(0, 4, 1, 5);
        assertEquals(Set.of(new BlockPos(0, 3, -1), new BlockPos(0, 4, -1)), fork.broken(Direction.NORTH, CLEAR));
        assertEquals(Set.of(new BlockPos(0, 3, 1), new BlockPos(0, 4, 1)), fork.broken(Direction.SOUTH, CLEAR));
    }

    @Test
    void ofTwoAsThickUpIsTheStem() {
        final Limbs limbs = new Tree().limb(1, Direction.EAST, 2, 5).trunk(5, 4).limbs();
        assertEquals(4, limbs.stem().size());
        assertEquals(1, limbs.limbs().size());
        assertEquals(1.5, limbs.limbs().get(0).east());
    }

    /** Blocks side by side that did not grow from one another are not one limb. */
    @Test
    void onlyJoinedWoodIsOneLimb() {
        final int up = 1 << Direction.UP.get3DDataValue();
        final int east = 1 << Direction.EAST.get3DDataValue();
        final List<Limbs.Wood> wood = List.of(new Limbs.Wood(BlockPos.ZERO, 8, up | east), new Limbs.Wood(new BlockPos(0, 1, 0), 8, east),
                new Limbs.Wood(new BlockPos(1, 0, 0), 2, 0), new Limbs.Wood(new BlockPos(1, 1, 0), 2, 0));
        assertEquals(2, new Limbs(wood).limbs().size());
    }

    @Test
    void theTreeTurnsOverItsFoot() {
        assertEquals(new BlockPos(0, 0, -5), Limbs.lying(new BlockPos(0, 5, 0), Direction.NORTH));
        assertEquals(new BlockPos(5, 0, 2), Limbs.lying(new BlockPos(0, 5, 2), Direction.EAST));
        assertEquals(new BlockPos(5, -2, 0), Limbs.lying(new BlockPos(2, 5, 0), Direction.EAST));
        assertEquals(new BlockPos(-5, 2, 1), Limbs.lying(new BlockPos(2, 5, 1), Direction.WEST));
        assertEquals(new BlockPos(3, 1, 4), Limbs.lying(new BlockPos(3, 4, -1), Direction.SOUTH));
    }

    @Test
    void woodWithNoFootBreaksNothing() {
        assertEquals(Set.of(), new Tree().block(0, 3, 0, 4).broken(Direction.NORTH, p -> true));
    }
}
