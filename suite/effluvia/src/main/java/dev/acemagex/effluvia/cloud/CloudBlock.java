package dev.acemagex.effluvia.cloud;

import dev.acemagex.effluvia.api.CloudLook;
import dev.acemagex.effluvia.engine.CellAccess;
import dev.acemagex.heddle.api.BodySize;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jetbrains.annotations.Nullable;

/**
 * One cell of open gas, 1 to 8 layers. It has no shape, so a player aims through it; anything may be placed into it; a
 * piston and an explosion destroy it; it drops nothing. Water and lava stop at it instead of washing it away. It holds no behaviour of its gas: it only
 * wakes the engine and says who stands in it.
 */
public final class CloudBlock extends Block implements LiquidBlockContainer {

    public static final IntegerProperty LAYERS = BlockStateProperties.LAYERS;

    private final CloudLook look;

    public CloudBlock(final CloudLook look) {
        super(properties(look));
        this.look = look;
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 1));
    }

    private static BlockBehaviour.Properties properties(final CloudLook look) {
        return BlockBehaviour.Properties.of()
                .replaceable()
                .pushReaction(PushReaction.DESTROY)
                .strength(1.5F, 0.0F)
                .noCollission()
                .noOcclusion()
                .noLootTable()
                .noTerrainParticles()
                .sound(SoundType.EMPTY)
                .lightLevel(s -> look.light())
                .isValidSpawn((s, l, p, e) -> false)
                .isRedstoneConductor((s, l, p) -> false)
                .isSuffocating((s, l, p) -> false)
                .isViewBlocking((s, l, p) -> false)
                .randomTicks();
    }

    public CloudLook look() {
        return look;
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS);
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return Shapes.empty();
    }

    /** A block that holds liquids but refuses them all is the only kind that a flowing liquid neither fills nor replaces. */
    @Override
    public boolean canPlaceLiquid(@Nullable final Player player, final BlockGetter level, final BlockPos pos, final BlockState state, final Fluid fluid) {
        return false;
    }

    @Override
    public boolean placeLiquid(final LevelAccessor level, final BlockPos pos, final BlockState state, final FluidState fluid) {
        return false;
    }

    @Override
    protected boolean skipRendering(final BlockState state, final BlockState beside, final Direction side) {
        return beside.is(this) && CloudFaces.covered(look.rising(), state.getValue(LAYERS), beside.getValue(LAYERS), side);
    }

    @Override
    protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState old, final boolean moved) {
        Wakes.wake(level, pos);
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState now, final boolean moved) {
        super.onRemove(state, level, pos, now, moved);
        if (!now.is(this)) {
            Wakes.gone(level, pos);
        }
    }

    @Override
    protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block block, final BlockPos from, final boolean moved) {
        Wakes.wake(level, pos);
    }

    @Override
    protected void entityInside(final BlockState state, final Level level, final BlockPos pos, final Entity entity) {
        if (level instanceof ServerLevel && entity instanceof final LivingEntity living && reaches(state.getValue(LAYERS), pos, living)) {
            Insides.inside(this, living);
        }
    }

    /**
     * Whether the gas in this cell reaches a body that touches the cell. It does for any of normal size. One that is smaller may stand
     * below a thin layer under the ceiling, or on something that rises above one on the floor.
     */
    private boolean reaches(final int layers, final BlockPos pos, final LivingEntity body) {
        if (BodySize.of(body) >= 1) return true;
        final double thick = layers / (double) CellAccess.MAX_LAYERS;
        return look.rising() ? body.getBoundingBox().maxY > pos.getY() + 1 - thick : body.getBoundingBox().minY < pos.getY() + thick;
    }

    /** Puts a cloud the engine has lost track of back into its queue. */
    @Override
    protected void randomTick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
        Wakes.wake(level, pos);
    }
}
