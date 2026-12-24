package dev.acemagex.handandhearth.stack;

import com.mojang.serialization.MapCodec;
import dev.acemagex.handandhearth.rules.Engine;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import java.util.Optional;
import javax.annotation.Nullable;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Up to eight layers on one another, each a real step of the block's shape. The use key lays one on top or takes the top one
 * off, and nothing opens. What may lie on it, what becomes of it and what it gives are the files' to say
 * (docs/stack.md); the station's file has the ID of the block.
 */
public final class StackBlock extends BaseEntityBlock {

    public static final int MOST = 8;
    public static final IntegerProperty LAYERS = IntegerProperty.create("layers", 0, MOST);
    public static final EnumProperty<Stands> STANDS = EnumProperty.create("stands", Stands.class);
    /** Each player does one thing at a time, wherever: a heap whose last layer is lifted takes its block with it. */
    private static final Presses PRESSES = new Presses();
    /** The same as this client sees it. In one game both run, each on a thread of its own. */
    private static final Presses SEEN = new Presses();
    private static final VoxelShape[] SHAPES = new VoxelShape[MOST + 1];

    static {
        SHAPES[0] = box(0, 0, 0, 16, 1, 16);
        for (int n = 1; n <= MOST; n++) SHAPES[n] = box(0, 0, 0, 16, 2 * n, 16);
    }

    @Nullable
    private final TagKey<Item> tool;
    private final boolean stays;

    /**
     * @param tool  what takes a layer off; null for an empty hand
     * @param stays whether the block is still there with nothing on it. One that is not is a heap: it begins where its thing
     *              is laid on the ground, and needs the ground
     */
    public StackBlock(final Properties properties, @Nullable final TagKey<Item> tool, final boolean stays) {
        // solid however low it is, or water would wash it away; and never dark inside
        super(properties.forceSolidOn().noOcclusion());
        this.tool = tool;
        this.stays = stays;
        registerDefaultState(stateDefinition.any().setValue(LAYERS, 0).setValue(STANDS, Stands.RIGHT));
    }

    public Optional<TagKey<Item>> tool() {
        return Optional.ofNullable(tool);
    }

    public boolean stays() {
        return stays;
    }

    // ---- the use key ---------------------------------------------------------------------------------------------------

    /** The main hand's click is always the stack's, so nothing is placed or eaten by missing. Sneaking leaves an item its own use. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || player.isSecondaryUseActive() && !stack.isEmpty()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        if (!(player instanceof ServerPlayer server) || !(level.getBlockEntity(pos) instanceof StackEntity here)) {
            if (level.isClientSide() && state.getValue(LAYERS) > 0 && lifts(player, stack)) pressed(player, Presses.Act.LIFT);
            return ItemInteractionResult.CONSUME;
        }
        return used(server, here, stack) ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    /**
     * The use key pressed by somebody who sneaks. The game passes a block over then if either hand holds anything, so a torch in
     * the off hand would keep a piece where it is. And it goes on asking while the key is down: what was just lifted is not
     * placed by the same press, wherever the player looks by then.
     */
    public static void usedSneaking(final PlayerInteractEvent.RightClickBlock e) {
        final Player player = e.getEntity();
        if (!player.isSecondaryUseActive() || e.getHand() != InteractionHand.MAIN_HAND) return;
        final Level level = e.getLevel();
        final BlockState state = level.getBlockState(e.getPos());
        if (e.getItemStack().isEmpty()) {
            if (e.getUseBlock().isDefault() && state.getBlock() instanceof StackBlock && state.getValue(LAYERS) > 0) e.setUseBlock(TriState.TRUE);
        } else if (presses(level).goesOn(player.getId(), Presses.Act.LIFT, level.getGameTime(), Util.getMillis())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.CONSUME);
        }
    }

    private static Presses presses(final Level level) {
        return level.isClientSide() ? SEEN : PRESSES;
    }

    /** Whether the key of this player may do that now. */
    static boolean pressed(final Player player, final Presses.Act act) {
        return presses(player.level()).may(player.getId(), act, player.level().getGameTime(), Util.getMillis());
    }

    /** Whether a click with this in the main hand is for the top layer: with an empty hand it is if the stack has no tool, or by the gesture that lifts at every station. */
    private boolean lifts(final Player player, final ItemStack held) {
        if (held.isEmpty()) return tool == null || player.isSecondaryUseActive();
        return tool != null && held.is(tool);
    }

    /** Whether the click did something. */
    private boolean used(final ServerPlayer player, final StackEntity here, final ItemStack held) {
        // a heap is made of what lies there: who may not build may not add to it or cut it down either
        if (!stays && !player.mayUseItemAt(here.getBlockPos(), Direction.UP, held)) return false;
        if (lifts(player, held)) return here.layers() > 0 && pressed(player, Presses.Act.LIFT) && lift(player, here, held);
        if (here.takes(held)) {
            if (!pressed(player, Presses.Act.LAY) || !told(player, here.mayTouch(new TouchActor.Player(player), TouchKind.INSERT, here.layers()))) return false;
            lay(player, here, held);
            return true;
        }
        if (held.isEmpty() && here.layers() > 0) say(player, Component.translatable("handandhearth.stack.needs_tool"));
        else if (held.has(Pieces.WORK.get()) && here.layers() < MOST) say(player, Component.translatable("handandhearth.stack.not_here"));
        return false;
    }

    static void lay(final ServerPlayer player, final StackEntity here, final ItemStack held) {
        here.lay(held);
        held.consume(1, player);
        final SoundType sound = here.getBlockState().getSoundType();
        sound(here, sound, sound.getPlaceSound());
    }

    private boolean lift(final ServerPlayer player, final StackEntity here, final ItemStack held) {
        if (!told(player, here.mayTouch(new TouchActor.Player(player), TouchKind.EXTRACT, here.layers() - 1))) return false;
        // the gesture is for what is half worked: a finished thing still wants its tool
        if (tool != null && held.isEmpty() && here.finished()) {
            say(player, Component.translatable("handandhearth.stack.needs_tool"));
            return false;
        }
        final SoundType sound = here.getBlockState().getSoundType();
        final Optional<ItemStack> off = here.lift(player);
        if (off.isEmpty()) {
            say(player, Component.translatable("handandhearth.stack.not_yet"));
            return false;
        }
        if (tool != null) held.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
        sound(here, sound, sound.getBreakSound());
        // into the hand if it is free, else the pack, else at their feet
        ItemHandlerHelper.giveItemToPlayer(player, off.get(), player.getInventory().selected);
        return true;
    }

    /** Whether the answer was yes; if not, they are told why. */
    static boolean told(final ServerPlayer player, final Verdict answer) {
        answer.reason().ifPresent(why -> say(player, why));
        return answer.passed();
    }

    private static void sound(final StackEntity here, final SoundType type, final SoundEvent sound) {
        here.getLevel().playSound(null, here.getBlockPos(), sound, SoundSource.BLOCKS, (type.getVolume() + 1) / 2, type.getPitch() * 0.8F);
    }

    /** Above the hotbar, where it does not pile up. */
    private static void say(final ServerPlayer player, final Component line) {
        player.displayClientMessage(line, true);
    }

    // ---- time ----------------------------------------------------------------------------------------------------------

    @Override
    protected void onPlace(final BlockState state, final Level level, final BlockPos pos, final BlockState before, final boolean moving) {
        super.onPlace(state, level, pos, before, moving);
        if (!before.is(this)) level.scheduleTick(pos, this, (int) Engine.LOOK);
    }

    @Override
    protected void tick(final BlockState state, final ServerLevel level, final BlockPos pos, final RandomSource random) {
        if (level.getBlockEntity(pos) instanceof StackEntity here) here.look();
        if (level.getBlockState(pos).is(this)) level.scheduleTick(pos, this, (int) Engine.LOOK);
    }

    @Override
    protected void neighborChanged(final BlockState state, final Level level, final BlockPos pos, final Block neighbour, final BlockPos from, final boolean moving) {
        super.neighborChanged(state, level, pos, neighbour, from, moving);
        if (!level.isClientSide() && level.getBlockEntity(pos) instanceof StackEntity here && here.layers() > 0) here.look();
    }

    // ---- the block -----------------------------------------------------------------------------------------------------

    /** Whatever takes the block away, each layer falls as it stands. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof StackEntity here) {
            for (final ItemStack s : here.fall()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s);
            // the game tells a comparator behind a solid block only of a block that has a signal itself
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, next, moving);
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

    @Override
    protected boolean hasAnalogOutputSignal(final BlockState state) {
        return true;
    }

    /** One for each layer. */
    @Override
    protected int getAnalogOutputSignal(final BlockState state, final Level level, final BlockPos pos) {
        return state.getValue(LAYERS);
    }

    @Override
    protected RenderShape getRenderShape(final BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new StackEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LAYERS, STANDS);
    }

    @Override
    protected MapCodec<StackBlock> codec() {
        return MapCodec.unit(this);
    }
}
