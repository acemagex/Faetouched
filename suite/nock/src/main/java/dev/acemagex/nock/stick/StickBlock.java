package dev.acemagex.nock.stick;

import com.mojang.serialization.MapCodec;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import dev.acemagex.nock.Nock;
import dev.acemagex.nock.item.NockItems;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * The tillering stick, two blocks tall: a bow is laid across its top and lifted off with the use key. Drawing and scraping are
 * picks on the bow itself ({@link StickPicks}). Every hand on it is asked of Heddle first. It has no screen.
 */
public final class StickBlock extends BaseEntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    /** Who asks, in Heddle's touch questions. */
    private static final ResourceLocation ASKER = Nock.id("tillering_stick");
    private static final MapCodec<StickBlock> CODEC = simpleCodec(StickBlock::new);
    private static final VoxelShape LOWER = Block.box(5, 0, 5, 11, 16, 11);
    private static final VoxelShape UPPER = Block.box(5, 0, 5, 11, 10, 11);

    public StickBlock(final Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override
    protected MapCodec<StickBlock> codec() {
        return CODEC;
    }

    /** The lower half's place, where the bow is kept. */
    static BlockPos foot(final BlockState state, final BlockPos pos) {
        return state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    private static Optional<StickEntity> stick(final BlockGetter level, final BlockState state, final BlockPos pos) {
        return level.getBlockEntity(foot(state, pos)) instanceof StickEntity stick ? Optional.of(stick) : Optional.empty();
    }

    // ---- hands ------------------------------------------------------------------------------------------------------

    /** One click, one thing: the main hand's click is always the stick's, so nothing is placed or eaten by missing. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        final Optional<StickEntity> found = stick(level, state, pos);
        if (found.isEmpty()) return ItemInteractionResult.sidedSuccess(level.isClientSide());
        final StickEntity stick = found.get();
        final Optional<InteractionHand> carrying = carrying(player);
        if (level.isClientSide() || !(player instanceof ServerPlayer server)) {
            // the client knows a press that lifts or lays for as long as the server does, or the key held on would go over to a block in either hand
            if (!stick.stillHeld(player) && (stick.held().isEmpty() ? carrying.isPresent() : lifting(player))) stick.pressed(player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (stick.stillHeld(server)) return ItemInteractionResult.SUCCESS;
        if (!stick.held().isEmpty()) {
            if (lifting(server) && take(server, stick)) stick.pressed(server);
        } else if (carrying.isPresent() && may(server, stick.getBlockPos(), TouchKind.INSERT)) {
            final ItemStack bow = server.getItemInHand(carrying.get());
            stick.lay(bow);
            bow.shrink(1);
            stick.pressed(server);
        }
        return ItemInteractionResult.SUCCESS;
    }

    private static Optional<InteractionHand> carrying(final Player player) {
        for (final InteractionHand hand : InteractionHand.values()) if (StickEntity.takes(player.getItemInHand(hand))) return Optional.of(hand);
        return Optional.empty();
    }

    /** The gesture that lifts the bow off, whatever the off hand holds: sneaking, with an empty main hand. */
    static boolean lifting(final Player player) {
        return player.isSecondaryUseActive() && player.getMainHandItem().isEmpty();
    }

    /** A use key pressed on a stick by somebody who sneaks: the game passes a block over then when either hand holds anything, and goes on asking while the key is down. */
    public static void usedSneaking(final PlayerInteractEvent.RightClickBlock e) {
        final Player player = e.getEntity();
        final BlockState state = e.getLevel().getBlockState(e.getPos());
        if (!player.isSecondaryUseActive() || !state.is(NockBlocks.TILLERING_STICK)) return;
        final Optional<StickEntity> stick = stick(e.getLevel(), state, e.getPos());
        if (stick.isEmpty()) return;
        if (stick.get().stillHeld(player)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.CONSUME);
        } else if (e.getHand() == InteractionHand.MAIN_HAND && e.getUseBlock().isDefault() && lifting(player) && !stick.get().held().isEmpty()) {
            e.setUseBlock(TriState.TRUE);
        }
    }

    /** A knife that misses the bow never cuts down the stick it lies on. */
    public static void scrapedPast(final PlayerInteractEvent.LeftClickBlock e) {
        if (!e.getItemStack().is(NockItems.SCRAPERS)) return;
        final BlockState state = e.getLevel().getBlockState(e.getPos());
        if (state.is(NockBlocks.TILLERING_STICK) && stick(e.getLevel(), state, e.getPos()).filter(s -> !s.held().isEmpty()).isPresent()) e.setCanceled(true);
    }

    /** Lifts the bow into the main hand, which {@link #lifting} found empty; while somebody draws it, it stays (server). Whether it was lifted. */
    static boolean take(final ServerPlayer player, final StickEntity stick) {
        if (stick.held().isEmpty() || !may(player, stick.getBlockPos(), TouchKind.EXTRACT)) return false;
        if (stick.busy()) {
            stick.say(player, Word.BUSY, 0);
            return false;
        }
        final ItemStack out = stick.lifted();
        stick.clear();
        player.setItemInHand(InteractionHand.MAIN_HAND, out);
        return true;
    }

    /**
     * Whether this player may touch the stick, or another place where Nock is at work, so; when not, they are told why. The game's own rules first (spawn protection, the
     * border, adventure mode), which Heddle asks only of breaking and placing; then whoever registered a guard with Heddle.
     */
    public static boolean may(final ServerPlayer player, final BlockPos foot, final TouchKind kind) {
        final ServerLevel level = player.serverLevel();
        if (!level.mayInteract(player, foot) || !player.mayBuild()) {
            say(player, Component.translatable("nock.not_here"));
            return false;
        }
        final Verdict v = HeddleApi.actions().mayTouch(new TouchActor.Player(player), level, foot, kind, ASKER);
        v.reason().ifPresent(why -> say(player, why));
        return v.passed();
    }

    /** Above the hotbar, where it does not pile up: only for what has no place on the bow. */
    private static void say(final ServerPlayer player, final Component line) {
        player.displayClientMessage(line, true);
    }

    // ---- time -------------------------------------------------------------------------------------------------------

    /** Asked for by the stick itself, only while a hand draws or bends the bow. */
    @Override
    protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
        if (level.getBlockEntity(pos) instanceof StickEntity stick) stick.pulled(level);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
        return level.isClientSide() ? createTickerHelper(type, NockBlocks.STICK.get(), (l, pos, s, stick) -> {
            if (!stick.held().isEmpty()) StickEntity.clientTick.accept(stick);
        }) : null;
    }

    // ---- two halves -------------------------------------------------------------------------------------------------

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? new StickEntity(pos, state) : null;
    }

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext context) {
        final BlockPos above = context.getClickedPos().above();
        if (above.getY() >= context.getLevel().getMaxBuildHeight() || !context.getLevel().getBlockState(above).canBeReplaced(context)) return null;
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(final Level level, final BlockPos pos, final BlockState state, final LivingEntity placer, final ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), Block.UPDATE_ALL);
    }

    @Override
    protected BlockState updateShape(final BlockState state, final Direction side, final BlockState next, final LevelAccessor level, final BlockPos pos, final BlockPos nextPos) {
        final DoubleBlockHalf half = state.getValue(HALF);
        if (side != half.getDirectionToOther()) return super.updateShape(state, side, next, level, pos, nextPos);
        return next.is(this) && next.getValue(HALF) != half ? state.setValue(FACING, next.getValue(FACING)) : Blocks.AIR.defaultBlockState();
    }

    /** In creative the upper half takes the lower one along without its drop. */
    @Override
    public BlockState playerWillDestroy(final Level level, final BlockPos pos, final BlockState state, final Player player) {
        if (!level.isClientSide() && player.isCreative() && state.getValue(HALF) == DoubleBlockHalf.UPPER && level.getBlockState(pos.below()).is(this)) {
            level.setBlock(pos.below(), Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        }
        return super.playerWillDestroy(level, pos, state, player);
    }

    /** Whatever takes the block away, the bow on it falls once. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof StickEntity stick && !stick.held().isEmpty()) {
            final ItemStack out = stick.lifted();
            stick.clear();
            StickEntity.fall(level, pos, out);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    // ---- looks ------------------------------------------------------------------------------------------------------

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? LOWER : UPPER;
    }

    @Override
    protected RenderShape getRenderShape(final BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected BlockState rotate(final BlockState state, final Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(final BlockState state, final Mirror mirror) {
        return state.rotate(mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }
}
