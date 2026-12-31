package dev.acemagex.wicket.client.doorway;

import dev.acemagex.wicket.doorway.Footing;
import java.util.List;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.BaseRailBlock;
import net.minecraft.world.level.block.BaseTorchBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CactusBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.DeadBushBlock;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.MushroomBlock;
import net.minecraft.world.level.block.PointedDripstoneBlock;
import net.minecraft.world.level.block.RedStoneWireBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SignBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.TallGrassBlock;
import net.minecraft.world.level.block.WitherRoseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.Shapes;

/** The land about the place where a player was last, as {@link Footing} asks for it. */
record Ground(Level level, LocalPlayer player) implements Footing.Land {

    private static final double TOUCHES = 1e-5;
    /** One walks through these unharmed. Whatever else is no obstacle may burn, hold, teleport or worse, so it counts as harm. */
    private static final List<Class<? extends Block>> HARMLESS = List.of(TallGrassBlock.class, DoublePlantBlock.class, FlowerBlock.class, MushroomBlock.class, SaplingBlock.class,
            CropBlock.class, DeadBushBlock.class, SnowLayerBlock.class, BaseTorchBlock.class, BaseRailBlock.class, RedStoneWireBlock.class, ButtonBlock.class, SignBlock.class,
            AbstractBannerBlock.class);

    @Override
    public boolean free(final AABB body) {
        return level.noCollision(player, body.deflate(TOUCHES));
    }

    @Override
    public double falls(final AABB body, final double most) {
        final AABB feet = body.deflate(TOUCHES, 0, TOUCHES);
        return -Shapes.collide(Direction.Axis.Y, feet, level.getBlockCollisions(player, feet.expandTowards(0, -most, 0)), -most);
    }

    @Override
    public boolean harms(final AABB body) {
        for (final BlockPos p : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ), BlockPos.containing(body.maxX, body.maxY, body.maxZ))) if (harms(p, level.getBlockState(p))) return true;
        return false;
    }

    private boolean harms(final BlockPos p, final BlockState s) {
        if (s.isAir()) return false;
        if (!s.getFluidState().isEmpty() || WalkNodeEvaluator.isBurningBlock(s)) return true;
        // a held key leads up it, and over whatever lies on top
        if (s.is(BlockTags.CLIMBABLE)) return true;
        final Block b = s.getBlock();
        if (!s.getCollisionShape(level, p).isEmpty()) return b instanceof CactusBlock || b instanceof PointedDripstoneBlock;
        return b instanceof WitherRoseBlock || HARMLESS.stream().noneMatch(c -> c.isInstance(b));
    }
}
