package dev.acemagex.dwindle.tiny;

import dev.acemagex.dwindle.Dwindle;
import dev.acemagex.dwindle.cells.TinyBlock;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a tiny player climbs (docs/climbing.md). To the game a whole block is a ladder, wherever in it one is: that is thin air for
 * somebody a body's width from the rungs. So they climb what they touch, and besides ladders and vines whatever is rough or woven.
 */
public final class Rough {

    /** Blocks that small fingers hold on to: bark, natural stone, brickwork, earth, leaves, cloth. */
    public static final TagKey<Block> ROUGH = TagKey.create(Registries.BLOCK, Dwindle.id("rough"));

    /** How near a wall is the one they press against, in widths of their body. */
    private static final double CLOSE = 0.1;
    /** The cosine of the farthest that they may look past a wall and still press against it: a little over 45 degrees, so that a corner counts. */
    private static final double TOWARD = 0.7;
    /** Less than any gap, so that the floor underfoot is no wall. */
    private static final double SKIN = 1e-3;

    private Rough() {
    }

    /** Whether they are on a ladder, a vine or cloth that hangs free: at most a body's width from what is seen of it, whichever way they go. */
    public static boolean hangs(final Player body) {
        final AABB box = body.getBoundingBox();
        return meets(body, box.inflate(box.getXsize(), 0, box.getZsize()), Rough::outline);
    }

    /**
     * Whether they press against something rough.
     *
     * @param press which way they mean to go, of any length
     */
    public static boolean against(final Player body, final Vec3 press) {
        final double most = press.horizontalDistance();
        return most > 0 && beside(body, d -> press.x * d.getStepX() + press.z * d.getStepZ() >= TOWARD * most);
    }

    /** Whether something rough is close beside them, on any side. */
    public static boolean beside(final Player body) {
        return beside(body, d -> true);
    }

    private static boolean beside(final Player body, final Predicate<Direction> side) {
        final AABB box = body.getBoundingBox().deflate(SKIN);
        final double way = SKIN + CLOSE * body.getBbWidth();
        for (final Direction d : Direction.Plane.HORIZONTAL) {
            if (side.test(d) && meets(body, box.move(d.getStepX() * way, 0, d.getStepZ() * way), Rough::wall)) return true;
        }
        return false;
    }

    /** What of a block counts. */
    private interface Part {
        VoxelShape of(BlockState state, BlockPos pos, Player body, CollisionContext context);
    }

    private static VoxelShape wall(final BlockState state, final BlockPos pos, final Player body, final CollisionContext context) {
        if (state.getBlock() instanceof TinyBlock) return TinyBlock.rest(body.level(), pos, ROUGH);
        return state.is(ROUGH) ? state.getCollisionShape(body.level(), pos, context) : Shapes.empty();
    }

    private static VoxelShape outline(final BlockState state, final BlockPos pos, final Player body, final CollisionContext context) {
        if (state.getBlock() instanceof TinyBlock) return TinyBlock.ladders(body.level(), pos);
        final boolean cloth = state.is(ROUGH) && state.getCollisionShape(body.level(), pos, context).isEmpty();
        return cloth || state.isLadder(body.level(), pos, body) ? state.getShape(body.level(), pos, context) : Shapes.empty();
    }

    private static boolean meets(final Player body, final AABB box, final Part part) {
        // not of this body: a scaffolding is a whole block to whoever holds one
        final CollisionContext context = CollisionContext.empty();
        for (final BlockPos pos : BlockPos.betweenClosed(Mth.floor(box.minX), Mth.floor(box.minY), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxY), Mth.floor(box.maxZ))) {
            final BlockState state = body.level().getBlockState(pos);
            if (state.isAir()) continue;
            final VoxelShape shape = part.of(state, pos, body, context);
            if (shape.isEmpty()) continue;
            final AABB here = box.move(-pos.getX(), -pos.getY(), -pos.getZ());
            for (final AABB piece : shape.toAabbs()) if (piece.intersects(here)) return true;
        }
        return false;
    }
}
