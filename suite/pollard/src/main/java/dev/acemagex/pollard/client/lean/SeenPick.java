package dev.acemagex.pollard.client.lean;

import dev.acemagex.pollard.rules.Askew;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * What a player looks at where trees lean: the block whose wood or leaves are seen under the crosshair, though it may stand
 * beside that place, and never one that stands there and is seen elsewhere (docs/leaning.md). The game's own hit on this
 * client is put right, and nothing else: to the server it is a hit like any other.
 */
public final class SeenPick {

    /** Which blocks may be seen beside their place, and where. */
    interface Trees {

        /** Whether a block like this may be. Asked of every block near the crosshair. */
        boolean strays(BlockState state);

        /** Whether it is wood, which is seen from outside only. */
        boolean solid(BlockState state);

        /** Where it is seen; none if it is where it stands. */
        Optional<Askew> seen(BlockState state, BlockGetter level, BlockPos at);
    }

    /**
     * A hit on a block as it is seen. The game takes its place to tell what is nearer, a creature or the block; what a click
     * is about is the same place on the block as it stands.
     */
    static final class Hit extends BlockHitResult {

        private final BlockHitResult stands;

        private Hit(final Vec3 seen, final BlockHitResult stands) {
            super(seen, stands.getDirection(), stands.getBlockPos(), stands.isInside());
            this.stands = stands;
        }
    }

    private static final Askew STRAIGHT = new Askew(Vec3.ZERO, Vec3.ZERO);
    /** Shares of the ray that are one: every block of a thick trunk's bark has the shape of the whole trunk. */
    private static final double SAME = 1e-7;
    private static final double JUST_IN = 1e-4;

    /** Whether {@link #stands} is at work: without it a hit would go out with the place where the block is seen. */
    private static boolean answered;
    /** What the look that is under way, or the last one, gave the game; none where blocks are drawn as they stand. */
    @Nullable
    private static HitResult given;

    private SeenPick() {
    }

    // ---- for the mixin ---------------------------------------------------------------------------------------------

    /** What is looked at, by the place where it is seen: the game's own hit, but where a tree that leans has a say. */
    public static HitResult seen(final HitResult own, final Entity who, final double reach, final float partial, final boolean fluids) {
        given = null;
        if (!answered || !Leaning.INSTANCE.shown()) return own;
        final Vec3 eye = who.getEyePosition(partial);
        final ClipContext ray = new ClipContext(eye, eye.add(who.getViewVector(partial).scale(reach)), ClipContext.Block.OUTLINE,
                fluids ? ClipContext.Fluid.ANY : ClipContext.Fluid.NONE, who);
        given = of(who.level(), ray, own, Leaning.INSTANCE);
        return given;
    }

    /** What the game goes by from here on: the hit on the block as it stands, if a hand reaches that too. */
    public static HitResult stands(final HitResult found, final Entity who, final double reach, final float partial) {
        answered = true;
        if (given == null) return found;
        final Vec3 eye = who.getEyePosition(partial);
        if (found.getType() != HitResult.Type.ENTITY) return stands(found, eye, reach);
        final ClipContext way = new ClipContext(eye, found.getLocation(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, who);
        return creature(found, given, who.level(), way, Leaning.INSTANCE, reach);
    }

    /** Whether the crosshair is on a tree by where that is seen, so its outline belongs there too. */
    static boolean bySight() {
        return given instanceof Hit;
    }

    /** What the look gave, by the place where it is seen; none where blocks are drawn as they stand. */
    @Nullable
    static HitResult given() {
        return given;
    }

    /** The hit on the block as it stands, whether a hand reaches it or not. */
    static HitResult standing(final HitResult seen) {
        return seen instanceof final Hit hit ? hit.stands : seen;
    }

    // ---- the pick --------------------------------------------------------------------------------------------------

    static HitResult of(final BlockGetter level, final ClipContext ray, final HitResult own, final Trees trees) {
        if (!(own instanceof final BlockHitResult hit)) return own;
        HitResult other = hit;
        if (tree(level, hit, trees)) {
            final BlockHitResult past = level.clip(new Past(ray, trees));
            // where another mod looks along the ray without asking it, its own hit stays
            if (tree(level, past, trees)) return own;
            other = past;
        }
        final Look look = new Look(level, ray, trees, other);
        BlockGetter.traverseBlocks(ray.getFrom(), other.getLocation(), look, Look::cell, l -> null);
        if (look.within) return own;
        return look.nearest == null ? other : new Hit(look.place(look.share), look.nearest);
    }

    /**
     * The creature that was found, or what was given before if wood is seen on the way to it. The game looks for creatures up to
     * the first thing only, but Cut Through looks on, past what one can walk through, to where its own ray meets a block as it
     * stands.
     */
    static HitResult creature(final HitResult found, final HitResult given, final BlockGetter level, final ClipContext way, final Trees trees, final double reach) {
        return of(level, way, level.clip(way), trees) instanceof Hit ? reached(given, way.getFrom(), reach) : found;
    }

    static HitResult stands(final HitResult seen, final Vec3 eye, final double reach) {
        return seen instanceof Hit ? reached(seen, eye, reach) : seen;
    }

    /** The hit on the block as it stands, or none, as the game has it, where a hand doesn't reach that or the place that is seen. */
    private static HitResult reached(final HitResult seen, final Vec3 eye, final double reach) {
        final HitResult stands = standing(seen);
        if (stands.getLocation().closerThan(eye, reach) && seen.getLocation().closerThan(eye, reach)) return stands;
        final Vec3 way = seen.getLocation().subtract(eye);
        return BlockHitResult.miss(seen.getLocation(), Direction.getNearest(way.x, way.y, way.z), BlockPos.containing(seen.getLocation()));
    }

    private static boolean tree(final BlockGetter level, final BlockHitResult hit, final Trees trees) {
        return hit.getType() == HitResult.Type.BLOCK && trees.strays(level.getBlockState(hit.getBlockPos()));
    }

    /** The same ray, past every block of a tree. */
    private static final class Past extends ClipContext {

        private final ClipContext ray;
        private final Trees trees;

        private Past(final ClipContext ray, final Trees trees) {
            super(ray.getFrom(), ray.getTo(), ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, CollisionContext.empty());
            this.ray = ray;
            this.trees = trees;
        }

        @Override
        public VoxelShape getBlockShape(final BlockState state, final BlockGetter level, final BlockPos at) {
            return trees.strays(state) ? Shapes.empty() : ray.getBlockShape(state, level, at);
        }

        @Override
        public VoxelShape getFluidShape(final FluidState state, final BlockGetter level, final BlockPos at) {
            return ray.getFluidShape(state, level, at);
        }
    }

    /** Goes along the ray and keeps the nearest wood or leaves as they are seen. */
    private static final class Look {

        private final BlockGetter level;
        private final ClipContext ray;
        private final Trees trees;
        private final Vec3 way;
        private final BlockPos.MutableBlockPos last = new BlockPos.MutableBlockPos();
        private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        private boolean begun;
        private double share;
        private BlockHitResult nearest;
        /** The cell of the nearest hit: once that is looked at, nothing nearer can come. */
        private BlockPos there;
        /** Whether the eye is within wood as it is seen, where nothing is seen to go by. */
        private boolean within;

        private Look(final BlockGetter level, final ClipContext ray, final Trees trees, final HitResult other) {
            this.level = level;
            this.ray = ray;
            this.trees = trees;
            way = ray.getTo().subtract(ray.getFrom());
            share = other.getType() == HitResult.Type.MISS ? 1 : other.getLocation().subtract(ray.getFrom()).dot(way) / way.lengthSqr();
        }

        private Vec3 place(final double much) {
            return ray.getFrom().add(way.scale(much));
        }

        /** Looks at this cell and those beside it, from which a tree may lean into it; not at what was beside the last one too. */
        private Boolean cell(final BlockPos cell) {
            for (int x = cell.getX() - 1; x <= cell.getX() + 1; x++) {
                for (int z = cell.getZ() - 1; z <= cell.getZ() + 1; z++) {
                    if (begun && cell.getY() == last.getY() && Math.abs(x - last.getX()) <= 1 && Math.abs(z - last.getZ()) <= 1) continue;
                    final BlockState state = level.getBlockState(at.set(x, cell.getY(), z));
                    if (trees.strays(state)) block(state, at.immutable());
                }
            }
            begun = true;
            last.set(cell);
            return within || cell.equals(there) ? Boolean.TRUE : null;
        }

        private void block(final BlockState state, final BlockPos pos) {
            final Askew by = trees.seen(state, level, pos).orElse(STRAIGHT);
            // the ray as it meets the block where that stands: straight still, and as far along it as it was
            final Vec3 from = by.stands(ray.getFrom(), pos);
            final Vec3 to = by.stands(ray.getTo(), pos);
            final BlockHitResult hit = level.clipWithInteractionOverride(from, to, pos, ray.getBlockShape(state, level, pos), state);
            if (hit == null) return;
            final double now = hit.getLocation().subtract(from).dot(to.subtract(from)) / to.distanceToSqr(from);
            if (hit.isInside()) {
                within |= trees.solid(state);
                // a head among leaves is among those that stand there, as in the game; what only seems to be there is seen through
                if (!pos.equals(BlockPos.containing(place(now)))) return;
            }
            final boolean nearer = now < share - SAME;
            if (!nearer && (nearest == null || now > share + SAME || holds(nearest) || !holds(hit))) return;
            share = now;
            nearest = hit;
            there = BlockPos.containing(place(now + SAME));
        }

        /** Whether the place that is hit lies in the block's own cell, as the server wants it. */
        private static boolean holds(final BlockHitResult hit) {
            final Vec3 out = Vec3.atLowerCornerOf(hit.getDirection().getNormal());
            return BlockPos.containing(hit.getLocation().subtract(out.scale(JUST_IN))).equals(hit.getBlockPos());
        }
    }
}
