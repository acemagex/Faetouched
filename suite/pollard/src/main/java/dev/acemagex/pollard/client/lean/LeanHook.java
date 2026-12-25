package dev.acemagex.pollard.client.lean;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * What the mixins ask. The game draws a block a little beside its place where the block says so, as it does with a flower;
 * Sodium asks the same two methods, and moves the block after it is lit. The mixins let a tree's blocks say so too. This
 * class is loaded with the first block there is, so it names nothing of Dynamic Trees.
 */
public final class LeanHook {

    /** Who knows which block goes where. Asked by the threads that build map sections. */
    interface Asked {

        boolean moves(BlockState state);

        /** Whether it is wood, which may be as thick as its block. Asked for every side of every block that is drawn. */
        boolean wood(BlockState state);

        Vec3 offset(BlockState state, BlockGetter level, BlockPos at);
    }

    private static volatile Asked asked;

    private LeanHook() {
    }

    /** From here on the blocks ask this one; null, and they stand where they stand. */
    static void ask(@Nullable final Asked who) {
        asked = who;
    }

    /** For the mixins. */
    public static boolean moves(final BlockState state) {
        final Asked who = asked;
        return who != null && who.moves(state);
    }

    /** For the mixins: where the block is drawn, seen from where the game would. */
    public static Vec3 offset(final Vec3 own, final BlockState state, final BlockGetter level, final BlockPos at) {
        final Asked who = asked;
        return who != null && who.moves(state) ? own.add(who.offset(state, level, at)) : own;
    }

    /**
     * For the mixins: how much of a side of its block this one covers. What is covered in full is left out of the drawing, as
     * the ground under a trunk and the earth beside it on a slope. Wood that leans has moved off it and shows a hole there,
     * so it covers nothing. Where light goes by the same shapes nothing changes.
     */
    public static VoxelShape covers(final VoxelShape own, final BlockState state) {
        final Asked who = asked;
        return who != null && who.wood(state) && !state.useShapeForLightOcclusion() ? Shapes.empty() : own;
    }

    /**
     * Whether all four mixins are in place, tried on a block that is as solid as a trunk. One of them alone would be worse
     * than none: the game stops where it learns that a solid block is drawn beside its place, and wood would be slanted
     * and not moved. To be asked before anybody is told of.
     */
    static boolean holds() {
        final BlockState log = Blocks.OAK_LOG.defaultBlockState();
        final Vec3 mark = new Vec3(0, 1, 0);
        ask(new Asked() {
            @Override
            public boolean moves(final BlockState state) {
                return state == log;
            }

            @Override
            public boolean wood(final BlockState state) {
                return state == log;
            }

            @Override
            public Vec3 offset(final BlockState state, final BlockGetter level, final BlockPos at) {
                return mark;
            }
        });
        try {
            if (!log.hasOffsetFunction() || !log.getOffset(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).equals(mark)) return false;
            if (!log.getFaceOcclusionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, Direction.UP).isEmpty()) return false;
            // what the game does with every block when tags come in: it throws here where the last is missing
            log.initCache();
            return true;
        } catch (final IllegalStateException refused) {
            return false;
        } finally {
            ask(null);
        }
    }
}
