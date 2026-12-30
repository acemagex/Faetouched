package dev.acemagex.dwindle.cells;

import dev.acemagex.heddle.api.SmallBodies;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * One real block full of tiny ones (docs/tiny-blocks.md). What stands in it is the block entity's; this asks there for its shape, its
 * sounds and what a tiny hand does. The light that its lamps give to the large world is a number of its state.
 */
public final class TinyBlock extends Block implements EntityBlock {

    /** What the real world sees of its lamps. */
    public static final IntegerProperty LIGHT = IntegerProperty.create("light", 0, 15);
    /** A lamp of 15 lights a room of tiny blocks, and the grass before the door no more than a candle does. */
    private static final int WEAKER = 4;

    /** Inside the block that was hit, not on its face. */
    private static final double SKIN = 1e-4;

    TinyBlock() {
        super(BlockBehaviour.Properties.of().strength(0.6f).sound(SoundType.WOOD).noOcclusion().dynamicShape().noLootTable()
                // or water would wash it away, and rain fall through its roofs: the game can't tell from a shape that differs from place to place
                .forceSolidOn()
                .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false).isValidSpawn((s, l, p, e) -> false)
                .lightLevel(s -> s.getValue(LIGHT)));
        registerDefaultState(defaultBlockState().setValue(LIGHT, 0));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LIGHT);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new TinyBlockEntity(pos, state);
    }

    /** What stands there; none where the block entity hasn't come yet. */
    public static TinyCells in(final BlockGetter level, final BlockPos pos) {
        return level.getBlockEntity(pos) instanceof TinyBlockEntity t ? t.cells() : TinyCells.NONE;
    }

    static int gives(final TinyCells cells) {
        return Mth.ceil((float) cells.brightest() / WEAKER);
    }

    /** Which tiny block a place in the world lies in; the nearest one, for a place on the edge. */
    public static BlockPos at(final TinyCells cells, final BlockPos pos, final Vec3 place) {
        final int last = cells.side() - 1;
        return new BlockPos(Math.clamp(Mth.floor((place.x - pos.getX()) * cells.side()), 0, last), Math.clamp(Mth.floor((place.y - pos.getY()) * cells.side()), 0, last),
                Math.clamp(Mth.floor((place.z - pos.getZ()) * cells.side()), 0, last));
    }

    /** The tiny block that a look or a click meets. */
    public static BlockPos at(final TinyCells cells, final BlockHitResult hit) {
        return at(cells, hit.getBlockPos(), hit.getLocation().subtract(Vec3.atLowerCornerOf(hit.getDirection().getNormal()).scale(SKIN)));
    }

    // ---- shapes -----------------------------------------------------------------------------------------------------

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return in(level, pos).outline();
    }

    @Override
    protected VoxelShape getCollisionShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return in(level, pos).body();
    }

    @Override
    protected VoxelShape getOcclusionShape(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return Shapes.empty();
    }

    /** Nothing of a real size stands or hangs on it. */
    @Override
    protected VoxelShape getBlockSupportShape(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return Shapes.empty();
    }

    /** What a tiny climber holds on to in it. */
    public static VoxelShape ladders(final BlockGetter level, final BlockPos pos) {
        return in(level, pos).ladders();
    }

    @Override
    protected boolean isPathfindable(final BlockState state, final PathComputationType type) {
        return false;
    }

    @Override
    protected boolean propagatesSkylightDown(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return true;
    }

    @Override
    protected float getShadeBrightness(final BlockState state, final BlockGetter level, final BlockPos pos) {
        return 1;
    }

    // ---- what one does with it --------------------------------------------------------------------------------------

    /** Steps sound as what is underfoot. */
    @Override
    public SoundType getSoundType(final BlockState state, final LevelReader level, final BlockPos pos, final Entity entity) {
        final TinyCells cells = in(level, pos);
        if (entity == null || cells == TinyCells.NONE) return super.getSoundType(state, level, pos, entity);
        final BlockPos under = at(cells, pos, entity.position().subtract(0, 0.5 / cells.side(), 0));
        final BlockState on = cells.state(cells.index(under.getX(), under.getY(), under.getZ()));
        return on.isAir() ? super.getSoundType(state, level, pos, entity) : on.getSoundType();
    }

    /** Doors, levers and chests are for tiny hands. */
    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        if (!SmallBodies.tiny(player) || !(level.getBlockEntity(pos) instanceof TinyBlockEntity here)) return InteractionResult.PASS;
        final BlockPos at = at(here.cells(), hit);
        if (!TinyWorks.works(here.cells().state(at.getX(), at.getY(), at.getZ()))) return InteractionResult.PASS;
        if (!level.isClientSide) TinyWorks.use(here, at, player);
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moved) {
        if (!state.is(next.getBlock()) && level.getBlockEntity(pos) instanceof TinyBlockEntity here) here.spill();
        super.onRemove(state, level, pos, next, moved);
    }
}
