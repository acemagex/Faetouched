package dev.acemagex.handandhearth.stack;

import dev.acemagex.handandhearth.data.Definitions.Kind;
import dev.acemagex.handandhearth.host.Presses;
import dev.acemagex.handandhearth.host.SlotsBlock;
import java.util.Set;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Up to eight layers on one another, each a real step of the block's shape. The use key lays one on top or takes the top one
 * off, and nothing opens. What may lie on it, what becomes of it and what it gives are the files' to say
 * (docs/stack.md); the station's file has the ID of the block.
 */
public final class StackBlock extends SlotsBlock {

    public static final int MOST = 8;
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 0, MOST);
    public static final EnumProperty<Stands> STANDS = EnumProperty.create("stands", Stands.class);
    private static final VoxelShape[] SHAPES = new VoxelShape[MOST + 1];

    static {
        SHAPES[0] = box(0, 0, 0, 16, 1, 16);
        for (int n = 1; n <= MOST; n++) SHAPES[n] = box(0, 0, 0, 16, 2 * n, 16);
    }

    private final boolean stays;

    /**
     * @param tool  what takes a layer off; null for an empty hand
     * @param stays whether the block is still there with nothing on it. One that is not is a heap: it begins where its thing
     *              is laid on the ground, and needs the ground
     */
    public StackBlock(final Properties properties, @Nullable final TagKey<Item> tool, final boolean stays) {
        // solid however low it is, or water would wash it away; and never dark inside
        super(properties.forceSolidOn().noOcclusion(), tool);
        this.stays = stays;
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 0).setValue(STANDS, Stands.RIGHT));
    }

    public boolean stays() {
        return stays;
    }

    /** Nothing grows on it: a layer is a thing that was laid. */
    @Override
    public Kind kind() {
        return Kind.places(false, Set.of());
    }

    // ---- the use key ---------------------------------------------------------------------------------------------------

    /** The main hand's click is always the stack's, so nothing is placed or eaten by missing. Sneaking leaves an item its own use. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() && !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer server) || !(level.getBlockEntity(pos) instanceof StackEntity here)) {
            if (level.isClientSide() && holds(state) && lifts(player, stack)) pressed(player, Presses.Act.LIFT);
            return ItemInteractionResult.CONSUME;
        }
        return used(server, here, stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    /** Whether the click did something. */
    private boolean used(final ServerPlayer player, final StackEntity here, final ItemStack held) {
        // a heap is made of what lies there: who may not build may not add to it or cut it down either
        if (!mayWork(player, here.getBlockPos(), held)) return false;
        final int layers = here.layers();
        // a thing in the hand goes on top, and all else is about the top layer; an empty stack and a full one have but one of the two
        final boolean top = layers == MOST || layers > 0 && (held.isEmpty() || lifts(player, held));
        return used(player, here, top ? layers - 1 : layers, held, act -> pressed(player, act));
    }

    /** A heap is as good as the ground: it is for those who may build. */
    @Override
    protected boolean mayWork(final ServerPlayer player, final BlockPos pos, final ItemStack with) {
        return stays || player.mayUseItemAt(pos, Direction.UP, with);
    }

    // ---- the block -----------------------------------------------------------------------------------------------------

    @Override
    protected boolean holds(final BlockState state) {
        return state.getValue(LAYERS) > 0;
    }

    @Override
    protected boolean canSurvive(final BlockState state, final LevelReader level, final BlockPos pos) {
        return stays || level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP);
    }

    @Override
    protected BlockState updateShape(final BlockState state, final Direction side, final BlockState neighbour, final LevelAccessor level, final BlockPos pos, final BlockPos from) {
        return side == Direction.DOWN && !state.canSurvive(level, pos) ? Blocks.AIR.defaultBlockState() : super.updateShape(state, side, neighbour, level, pos, from);
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return SHAPES[state.getValue(LAYERS)];
    }

    /** One for each layer. */
    @Override
    protected int getAnalogOutputSignal(final BlockState state, final Level level, final BlockPos pos) {
        return state.getValue(LAYERS);
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new StackEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS, STANDS);
    }
}
