package dev.acemagex.handandhearth.board;

import com.mojang.serialization.MapCodec;
import dev.acemagex.handandhearth.HearthBlocks;
import dev.acemagex.handandhearth.surface.Grid;
import java.util.Map;
import java.util.stream.Collectors;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The pattern board: six patterns on pegs, for a station nearby to go by (docs/board.md). Set against the side of a block it hangs there,
 * anywhere else it stands on feet of its own. Everything on it is worked at the pegs, which are Helve's parts.
 */
public final class BoardBlock extends BaseEntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty STANDING = BooleanProperty.create("standing");
    private static final MapCodec<BoardBlock> CODEC = simpleCodec(BoardBlock::new);

    private static final double FOOT_HIGH = 0.125;
    private static final double FOOT_LONG = 0.5;
    private static final Map<Direction, VoxelShape> HUNG = Direction.Plane.HORIZONTAL.stream().collect(Collectors.toMap(d -> d, d -> span(new Pegs(d, false), 0)));
    private static final Map<Direction, VoxelShape> STANDS = Direction.Plane.HORIZONTAL.stream().collect(Collectors.toMap(d -> d, d -> Shapes.or(span(new Pegs(d, true), FOOT_HIGH),
            box(-0.4375, -0.3125, FOOT_LONG, d), box(0.3125, 0.4375, FOOT_LONG, d))));

    public BoardBlock(final Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(STANDING, false));
    }

    /** The board itself, from this height up. */
    private static VoxelShape span(final Pegs pegs, final double from) {
        return between(Grid.turned(-0.5, from, pegs.face() - Pegs.THICK, pegs.front()), Grid.turned(0.5, 1, pegs.face(), pegs.front()));
    }

    private static VoxelShape box(final double left, final double right, final double deep, final Direction front) {
        return between(Grid.turned(left, 0, -deep / 2, front), Grid.turned(right, FOOT_HIGH, deep / 2, front));
    }

    /** Two corners, from the middle of the block's floor. */
    private static VoxelShape between(final Vec3 a, final Vec3 b) {
        return Shapes.create(new AABB(a.add(0.5, 0, 0.5), b.add(0.5, 0, 0.5)));
    }

    static Pegs pegs(final BlockState state) {
        return new Pegs(state.getValue(FACING), state.getValue(STANDING));
    }

    @Override
    protected MapCodec<BoardBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext at) {
        final Direction face = at.getClickedFace();
        return face.getAxis().isHorizontal() ? defaultBlockState().setValue(FACING, face)
                : defaultBlockState().setValue(FACING, at.getHorizontalDirection().getOpposite()).setValue(STANDING, true);
    }

    /** Whoever sets it up sees which station it serves. */
    @Override
    public void setPlacedBy(final Level level, final BlockPos pos, final BlockState state, @Nullable final LivingEntity by, final ItemStack stack) {
        super.setPlacedBy(level, pos, state, by, stack);
        if (by instanceof final ServerPlayer player && level.getBlockEntity(pos) instanceof final BoardEntity here) here.shows(player);
    }

    /** Whatever takes the block away, its patterns fall once, and no station goes by them any more. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof final BoardEntity here) Containers.dropContents(level, pos, here.empty());
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new BoardEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, HearthBlocks.BOARD.get(), (l, pos, s, here) -> here.tick());
    }

    @Override
    protected RenderShape getRenderShape(final BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return (state.getValue(STANDING) ? STANDS : HUNG).get(state.getValue(FACING));
    }

    @Override
    protected BlockState rotate(final BlockState state, final Rotation by) {
        return state.setValue(FACING, by.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(final BlockState state, final Mirror by) {
        return state.rotate(by.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, STANDING);
    }
}
