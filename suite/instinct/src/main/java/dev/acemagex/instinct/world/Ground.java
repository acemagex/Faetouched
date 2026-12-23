package dev.acemagex.instinct.world;

import dev.acemagex.instinct.way.Line;
import java.util.EnumSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.VoxelShape;

/** The land under and round a creature at its full size, from the blocks' real shapes. */
final class Ground implements Line.Land {
    /** What the game's way-finding keeps a creature from, itself or a block beside it, unless its kind does not mind it. */
    private static final Set<PathType> HARM = EnumSet.of(PathType.LAVA, PathType.DAMAGE_FIRE, PathType.DANGER_FIRE, PathType.DAMAGE_OTHER, PathType.DANGER_OTHER,
            PathType.DAMAGE_CAUTIOUS, PathType.POWDER_SNOW, PathType.DANGER_POWDER_SNOW, PathType.STICKY_HONEY);

    private final Mob mob;
    private final Level level;
    private final double half;
    private final double high;

    Ground(final Mob mob) {
        this.mob = mob;
        level = mob.level();
        half = mob.getBbWidth() / 2.0;
        high = mob.getBbHeight();
    }

    @Override
    public double ground(final double x, final double y, final double z, final double up, final double down) {
        if (!loaded(x, y, z)) return Double.NaN;
        double top = Double.NaN;
        for (final VoxelShape s : level.getBlockCollisions(mob, new AABB(x - half, y - down - 0.02, z - half, x + half, y + up, z + half))) {
            final double t = s.max(Direction.Axis.Y);
            if (t <= y + up + 0.01 && t >= y - down - 0.01 && !(t <= top)) top = t;
        }
        return top;
    }

    /** Whether all of its box, and the block beside it that a look at harm asks for, is loaded: a look must load nothing. */
    private boolean loaded(final double x, final double y, final double z) {
        final double r = half + 1;
        return level.hasChunksAt(BlockPos.containing(x - r, y, z - r), BlockPos.containing(x + r, y, z + r));
    }

    @Override
    public boolean room(final double x, final double y, final double z) {
        if (!loaded(x, y, z)) return false;
        final AABB box = new AABB(x - half, y + 0.01, z - half, x + half, y + high, z + half);
        if (!level.noBlockCollision(mob, box) || level.containsAnyLiquid(box)) return false;
        final PathType kind = WalkNodeEvaluator.getPathTypeStatic(mob, BlockPos.containing(x, y + 0.01, z));
        return !HARM.contains(kind) || mob.getPathfindingMalus(kind) == 0;
    }

    /** How far apart two looks may be: a narrow body would step over a gap that a wide one cannot miss. */
    private double pace() {
        return half * 2 >= 1.5 ? 1 : 0.5;
    }

    Line.Seen look(final double dx, final double dz, final double most, final Line.Steep steep) {
        return Line.look(this, mob.getX(), mob.getY(), mob.getZ(), dx, dz, most, mob.maxUpStep(), pace(), steep);
    }
}
