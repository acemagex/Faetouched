package dev.acemagex.handandhearth.vessel;

import dev.acemagex.handandhearth.data.Definitions.Kind;
import dev.acemagex.handandhearth.data.HearthData;
import dev.acemagex.handandhearth.data.Stationed;
import dev.acemagex.handandhearth.host.HostBlock;
import dev.acemagex.handandhearth.host.Pieces;
import dev.acemagex.handandhearth.host.Presses;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import java.util.Optional;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.fluids.FluidActionResult;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;
import net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction;
import net.neoforged.neoforge.fluids.capability.IFluidHandlerItem;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.wrapper.PlayerMainInvWrapper;

/**
 * A tub, a pot, a kettle: things and a fluid go in together and are worked as one batch (docs/vessel.md). A click puts one in or
 * takes a stack out, a bucket pours and draws, and nothing opens. Its lid is a part of Helve's. The station's file has the ID of
 * the block.
 */
public final class VesselBlock extends HostBlock implements Stationed {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Whether its lid is on it. */
    public static final BooleanProperty LID = BooleanProperty.create("lid");
    /** How full it is: 0 is empty. */
    public static final IntegerProperty FILL = IntegerProperty.create("fill", 0, VesselEntity.FULL);

    private final Body body;
    private final VoxelShape shape;

    public VesselBlock(final Properties properties, final Body body) {
        // light gets into it: its readings are taken at the vessel itself
        super(properties.noOcclusion());
        this.body = body;
        final double in = 16 * body.inset();
        this.shape = box(in, 0, in, 16 - in, 16 * body.height(), 16 - in);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LID, false).setValue(FILL, 0));
    }

    public Body body() {
        return body;
    }

    /** How much of a fluid goes in, in thousandths of a bucket. */
    int holds() {
        return body.holds();
    }

    @Override
    public Kind kind() {
        return Kind.vessel(body.holds());
    }

    @Override
    protected boolean holds(final BlockState state) {
        return state.getValue(FILL) > 0;
    }

    // ---- the use key ---------------------------------------------------------------------------------------------------

    /** Whether this is for the vessel and not to be placed against it, as both sides can tell. */
    private static boolean works(final Level level, final BlockState state, final ItemStack stack) {
        return fuel(level, state, stack) || pourable(stack) || stack.has(Pieces.WORK.get()) || VesselEntity.wants(HearthData.of(level), BuiltInRegistries.BLOCK.getKey(state.getBlock()), stack);
    }

    /** Whether it holds a fluid, or could. */
    private static boolean pourable(final ItemStack stack) {
        return stack.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM) != null;
    }

    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (hand != InteractionHand.MAIN_HAND || stack.isEmpty() || player.isSecondaryUseActive()) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        // the key that took this out is still down: it does not eat or place it
        if (lifting(player)) return ItemInteractionResult.CONSUME;
        if (!works(level, state, stack)) return ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION;
        return player instanceof final ServerPlayer server && level.getBlockEntity(pos) instanceof final VesselEntity here && used(server, here, stack, act -> pressed(server, act))
                ? ItemInteractionResult.SUCCESS : ItemInteractionResult.CONSUME;
    }

    /** With an empty hand, sneaking or not. The game asks this too for whatever in the hand is not for the vessel. */
    @Override
    protected InteractionResult useWithoutItem(final BlockState state, final Level level, final BlockPos pos, final Player player, final BlockHitResult hit) {
        if (!player.getMainHandItem().isEmpty() || !holds(state)) return InteractionResult.PASS;
        if (!(player instanceof final ServerPlayer server) || !(level.getBlockEntity(pos) instanceof final VesselEntity here)) {
            if (level.isClientSide()) pressed(player, Presses.Act.LIFT);
            return InteractionResult.CONSUME;
        }
        return used(server, here, ItemStack.EMPTY, act -> pressed(server, act)) ? InteractionResult.SUCCESS : InteractionResult.CONSUME;
    }

    /**
     * What the use key does at the mouth, with this in the main hand; whether it did anything.
     *
     * @param may whether the key may do that now: one held down goes on with what it began
     */
    boolean used(final ServerPlayer player, final VesselEntity here, final ItemStack held, final Predicate<Presses.Act> may) {
        here.look();
        if (here.fills(held).isPresent()) return fill(player, here, held, may);
        if (held.isEmpty() && here.isEmpty()) return false;
        if (!here.open()) {
            say(player, Component.translatable("handandhearth.vessel.shut"));
            return false;
        }
        if (held.isEmpty()) return may.test(Presses.Act.LIFT) && take(player, here);
        if (here.fits(held.copyWithCount(1), true) > 0) {
            if (!may.test(Presses.Act.LAY) || !told(player, here.mayTouch(new TouchActor.Player(player), TouchKind.INSERT))) return false;
            put(here, held, 1);
            held.consume(1, player);
            return true;
        }
        if (pourable(held)) return pour(player, here, held, may);
        if (fuel(here.getLevel(), here.getBlockState(), held)) say(player, Component.translatable("handandhearth.station.full"));
        else if (here.wants(held)) say(player, Component.translatable("handandhearth.vessel.no_more"));
        else if (held.has(Pieces.WORK.get())) say(player, Component.translatable("handandhearth.station.not_here"));
        return false;
    }

    /** Puts so many of these in; no more than fit. */
    void put(final VesselEntity here, final ItemStack stack, final int count) {
        here.add(stack, count);
        final SoundType sound = here.getBlockState().getSoundType();
        sound(here, sound, sound.getPlaceSound());
    }

    private static boolean take(final ServerPlayer player, final VesselEntity here) {
        if (!told(player, here.mayTouch(new TouchActor.Player(player), TouchKind.EXTRACT))) return false;
        final SoundType sound = here.getBlockState().getSoundType();
        final Optional<ItemStack> out = here.take(player);
        if (out.isEmpty()) {
            // whoever heard of the making left nothing of it
            if (here.isEmpty()) return true;
            say(player, Component.translatable(here.flows(true, player).isEmpty() ? "handandhearth.station.not_yet" : "handandhearth.vessel.a_fluid"));
            return false;
        }
        sound(here, sound, sound.getBreakSound());
        give(player, out.get());
        return true;
    }

    /** What holds something is poured out, and what is empty is filled; a key held down does not draw off again what it has just poured in. */
    private static boolean pour(final ServerPlayer player, final VesselEntity here, final ItemStack held, final Predicate<Presses.Act> may) {
        final boolean in = FluidUtil.getFluidContained(held).isPresent();
        if (!may.test(in ? Presses.Act.LAY : Presses.Act.LIFT) || !told(player, here.mayTouch(new TouchActor.Player(player), in ? TouchKind.INSERT : TouchKind.EXTRACT))) return false;
        final VesselFluids fluids = new VesselFluids(here, player);
        final IItemHandler pack = new PlayerMainInvWrapper(player.getInventory());
        final FluidActionResult done = !in ? FluidUtil.tryFillContainerAndStow(held, fluids, pack, Integer.MAX_VALUE, player, true)
                : pours(held, fluids) ? FluidUtil.tryEmptyContainerAndStow(held, fluids, pack, Integer.MAX_VALUE, player, true) : FluidActionResult.FAILURE;
        if (done.isSuccess()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, done.getResult());
            return true;
        }
        say(player, Component.translatable(in ? "handandhearth.vessel.no_more" : "handandhearth.vessel.no_fluid"));
        return false;
    }

    /** Whether one of these gives as much as fits. A bucket gives all or nothing, and NeoForge would take one from a stack of them before it finds that out. */
    private static boolean pours(final ItemStack held, final VesselFluids into) {
        final IFluidHandlerItem one = held.copyWithCount(1).getCapability(Capabilities.FluidHandler.ITEM);
        if (one == null) return false;
        final FluidStack all = one.drain(Integer.MAX_VALUE, FluidAction.SIMULATE);
        final int goes = into.fill(all, FluidAction.SIMULATE);
        return goes > 0 && !one.drain(all.copyWithAmount(goes), FluidAction.SIMULATE).isEmpty();
    }

    /** What the use key does at the lid: it turns it, whatever is in the hand, unless that fills a pool. */
    void turn(final ServerPlayer player, final VesselEntity here, final ItemStack held) {
        if (here.fills(held).isPresent()) {
            fill(player, here, held, act -> true);
            return;
        }
        here.turn();
        final SoundType sound = here.getBlockState().getSoundType();
        sound(here, sound, sound.getHitSound());
    }

    // ---- the block -----------------------------------------------------------------------------------------------------

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext at) {
        return defaultBlockState().setValue(FACING, at.getHorizontalDirection().getOpposite());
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
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return shape;
    }

    @Override
    protected int getAnalogOutputSignal(final BlockState state, final Level level, final BlockPos pos) {
        return level.getBlockEntity(pos) instanceof final VesselEntity here && !here.isEmpty() ? 1 + (int) (14 * here.full()) : 0;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new VesselEntity(pos, state);
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LID, FILL);
    }
}
