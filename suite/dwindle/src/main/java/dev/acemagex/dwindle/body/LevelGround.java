package dev.acemagex.dwindle.body;

import dev.acemagex.dwindle.rules.Room;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** A world, asked for room for one player's body of some size. */
final class LevelGround implements Room.Ground {

    private final ServerLevel level;
    private final ServerPlayer player;
    private final EntityDimensions body;
    private final Vec3 eyes;
    private boolean carried;

    /**
     * @param body the box of the size to come
     * @param eyes where the small body looks from
     */
    LevelGround(final ServerLevel level, final ServerPlayer player, final EntityDimensions body, final Vec3 eyes) {
        this.level = level;
        this.player = player;
        this.body = body;
        this.eyes = eyes;
    }

    double halfWidth() {
        return body.width() / 2.0;
    }

    /** Asks for no floor, if something carries them through the air here, as wings do. */
    LevelGround carried(final boolean is) {
        carried = is;
        return this;
    }

    /** Has the land around a place there. In a chunk that isn't, the game calls solid rock free. */
    LevelGround loads(final double x, final double z) {
        final double r = halfWidth() + 1;
        for (int cx = SectionPos.blockToSectionCoord(x - r); cx <= SectionPos.blockToSectionCoord(x + r); cx++) {
            for (int cz = SectionPos.blockToSectionCoord(z - r); cz <= SectionPos.blockToSectionCoord(z + r); cz++) level.getChunk(cx, cz);
        }
        return this;
    }

    private AABB box(final double x, final double y, final double z) {
        return body.makeBoundingBox(x, y, z);
    }

    @Override
    public boolean fits(final double x, final double y, final double z) {
        return free(x, y, z) && stands(box(x, y, z));
    }

    /** Nothing in the way, nothing that harms, the land known, inside the world. */
    boolean free(final double x, final double y, final double z) {
        final AABB box = box(x, y, z);
        if (box.minY < level.getMinBuildHeight() || !level.getWorldBorder().isWithinBounds(box)) return false;
        // without the heights: with them the game answers no for all that lies above the build limit
        if (!level.hasChunksAt(Mth.floor(box.minX), Mth.floor(box.minZ), Mth.floor(box.maxX), Mth.floor(box.maxZ))) return false;
        return empty(x, y, z) && !harms(box);
    }

    /** Nothing in the way, whatever else is wrong with the place. */
    boolean empty(final double x, final double y, final double z) {
        return level.noCollision(asks(), box(x, y, z).deflate(1e-7));
    }

    /** Who asks for the way blocks stand. Some let a tiny player through where nobody larger passes, so a body to come asks as nobody. */
    @Nullable
    private ServerPlayer asks() {
        return body.width() > player.getBbWidth() + 1e-6 ? null : player;
    }

    private boolean harms(final AABB box) {
        for (final BlockPos pos : inside(box)) {
            final BlockState state = level.getBlockState(pos);
            if (state.isAir()) continue;
            if (state.getFluidState().is(FluidTags.LAVA) || state.is(BlockTags.FIRE) || state.is(Blocks.POWDER_SNOW) || CampfireBlock.isLitCampfire(state)) return true;
        }
        return false;
    }

    /** Something to stand on within a block below, or water; one who flies or is carried needs neither. */
    private boolean stands(final AABB box) {
        if (carried || player.getAbilities().flying) return true;
        final AABB below = box.move(0, -1, 0);
        if (!level.noCollision(asks(), below)) return true;
        for (final BlockPos pos : inside(below)) if (level.getFluidState(pos).is(FluidTags.WATER)) return true;
        return false;
    }

    private static Iterable<BlockPos> inside(final AABB box) {
        final AABB in = box.deflate(1e-6);
        return BlockPos.betweenClosed(Mth.floor(in.minX), Mth.floor(in.minY), Mth.floor(in.minZ), Mth.floor(in.maxX), Mth.floor(in.maxY), Mth.floor(in.maxZ));
    }

    @Override
    public boolean sees(final double x, final double y, final double z) {
        for (final double part : Room.SEEN_AT) {
            final Vec3 to = new Vec3(x, y + body.height() * part, z);
            if (level.clip(new ClipContext(eyes, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player)).getType() == HitResult.Type.MISS) return true;
        }
        return false;
    }
}
