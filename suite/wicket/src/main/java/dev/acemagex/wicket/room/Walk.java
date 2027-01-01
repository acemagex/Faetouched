package dev.acemagex.wicket.room;

import dev.acemagex.wicket.doorway.Doorway;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Whether somebody who arrives in a castle gets to its door on foot. It is looked at block by block and generously: a door counts as
 * open, a lantern as no hindrance and every fall as survived, since nothing hurts anybody there. So a castle of which it says no is one
 * that nobody can use.
 */
public final class Walk {

    /** No way is looked for farther than this from where they arrive, nor over more places. */
    private static final int FAR = 48, MOST = 200_000;
    /** What one steps over, and what one jumps onto. */
    private static final double STEP = 0.6, JUMP = 1.2;
    /** Half of how broad they are. */
    private static final double HALF = 0.3;

    private final BlockGetter land;

    private Walk(final BlockGetter land) {
        this.land = land;
    }

    /** @param arrives where their feet are when they come */
    public static boolean leadsToTheDoor(final BlockGetter land, final Vec3 arrives) {
        final Walk w = new Walk(land);
        // whoever isn't put on the middle of a block stands in its neighbours too
        final Set<BlockPos> all = new HashSet<>();
        for (final double x : new double[] {arrives.x - HALF, arrives.x + HALF}) for (final double z : new double[] {arrives.z - HALF, arrives.z + HALF}) all.add(BlockPos.containing(x, arrives.y, z));
        return all.stream().allMatch(w::fits) && all.stream().anyMatch(w::leads);
    }

    private boolean leads(final BlockPos from) {
        final Deque<BlockPos> next = new ArrayDeque<>();
        final Set<BlockPos> seen = new HashSet<>();
        add(from, from, next, seen);
        while (!next.isEmpty() && seen.size() < MOST) {
            final BlockPos p = next.poll();
            if (Doorway.CASTLE.within(p.getBottomCenter().add(0, 1, -0.1))) return true;
            for (final Direction d : Direction.Plane.HORIZONTAL) {
                final BlockPos q = p.relative(d);
                if (fits(q)) add(from, q, next, seen);
                else if (height(q) <= JUMP && lets(p.above(2)) && fits(q.above())) add(from, q.above(), next, seen);
            }
            if ((swims(p) || climbs(p)) && fits(p.above())) add(from, p.above(), next, seen);
        }
        return false;
    }

    /** Where they come to stand from there. Out of the world is nowhere: who falls there is led back to where they arrived. */
    private void add(final BlockPos from, final BlockPos at, final Deque<BlockPos> next, final Set<BlockPos> seen) {
        if (Math.abs(at.getX() - from.getX()) > FAR || Math.abs(at.getZ() - from.getZ()) > FAR) return;
        BlockPos p = at;
        while (!carries(p)) {
            p = p.below();
            if (p.getY() < land.getMinBuildHeight()) return;
        }
        if (seen.add(p)) next.add(p);
    }

    private VoxelShape shape(final BlockPos p) {
        return land.getBlockState(p).getCollisionShape(land, p);
    }

    private double height(final BlockPos p) {
        final VoxelShape s = shape(p);
        return s.isEmpty() ? 0 : s.max(Direction.Axis.Y);
    }

    private boolean lets(final BlockPos p) {
        final BlockState b = land.getBlockState(p);
        return shape(p).isEmpty() || b.is(BlockTags.DOORS) || b.is(BlockTags.TRAPDOORS) || b.is(BlockTags.FENCE_GATES) || climbs(p);
    }

    /** Somebody has room with their feet there. */
    private boolean fits(final BlockPos feet) {
        return (lets(feet) || height(feet) <= STEP) && lets(feet.above());
    }

    private boolean carries(final BlockPos feet) {
        return !shape(feet).isEmpty() || !shape(feet.below()).isEmpty() || swims(feet) || climbs(feet);
    }

    private boolean swims(final BlockPos p) {
        return !land.getFluidState(p).isEmpty();
    }

    private boolean climbs(final BlockPos p) {
        return land.getBlockState(p).is(BlockTags.CLIMBABLE);
    }
}
