package dev.acemagex.anneal.station;

import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.data.Definitions;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.heddle.api.HeddleApi;
import dev.acemagex.heddle.api.TestSwitch;
import dev.acemagex.heddle.api.TouchActor;
import dev.acemagex.heddle.api.TouchKind;
import dev.acemagex.heddle.api.Verdict;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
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
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * A station worked by hand: a piece is laid on it and lifted off with the use key. Every hand on it is asked of Heddle first,
 * so whoever holds the station (a Stint visit) or guards the place has the last word. It has no screen.
 */
public abstract class StationBlock extends BaseEntityBlock {

    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    /** Who asks, in Heddle's touch questions. */
    public static final ResourceLocation ASKER = ResourceLocation.fromNamespaceAndPath("anneal", "station");
    /** How the names of the rows' own smiths begin, who are stand-ins too. */
    private static final String ROW_SMITH = "anneal_";

    protected StationBlock(final Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    /** What the use key does when no piece is laid down (server). */
    protected abstract void used(ServerPlayer player, StationEntity station, Direction face);

    /** A piece was laid down by this player (server). */
    protected void laid(final ServerPlayer player, final StationEntity station) {
    }

    /** A piece was lifted off by this player (server). */
    protected void lifted(final ServerPlayer player, final BlockPos pos) {
    }

    /** One click, one thing: the main hand's click is always the station's, so nothing is placed or eaten by missing. */
    @Override
    protected ItemInteractionResult useItemOn(final ItemStack stack, final BlockState state, final Level level, final BlockPos pos, final Player player,
            final InteractionHand hand, final BlockHitResult hit) {
        if (!(level.getBlockEntity(pos) instanceof StationEntity station)) return ItemInteractionResult.sidedSuccess(level.isClientSide());
        if (level.isClientSide() || !(player instanceof ServerPlayer server)) {
            // the client knows a press that lifts or lays for as long as the server does, or the key held on would go over to a block in either hand
            final boolean moves = station.held().isEmpty() ? Hands.carrying(AnnealData.client(), player).isPresent() : lifting(player);
            if (!station.stillHeld(player) && moves) station.pressed(player);
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (machine(server)) return ItemInteractionResult.CONSUME;
        if (lifting(server) && !station.held().isEmpty()) {
            take(server, station);
            return ItemInteractionResult.SUCCESS;
        }
        final Definitions<Item> defs = AnnealData.server();
        final Optional<InteractionHand> carrying = Hands.carrying(defs, server);
        if (station.held().isEmpty() && carrying.isPresent()) {
            if (!station.stillHeld(server) && may(server, pos, TouchKind.INSERT)) {
                final ItemStack held = server.getItemInHand(carrying.get());
                final ItemStack piece = AnnealItems.laid(defs, held, level.getGameTime());
                if (!piece.isEmpty()) {
                    held.shrink(1);
                    station.lay(piece);
                    station.pressed(server);
                    AnnealSounds.play(level, pos, AnnealSounds.LAID, 0.6f, 1);
                    station.reading().flatMap(Reading::danger).ifPresent(line -> say(server, line));
                    laid(server, station);
                }
            }
        } else {
            used(server, station, hit.getDirection());
        }
        return ItemInteractionResult.SUCCESS;
    }

    /**
     * Whether a machine clicks here as a player does, such as Create's deployer. It works no station: metal can be lost by a hand on
     * it, and only a player reads the word that comes first. It may also carry its owner's ID, so their visit would count as its own.
     */
    public static boolean machine(final Player player) {
        return player instanceof FakePlayer && !(TestSwitch.on() && player.getGameProfile().getName().startsWith(ROW_SMITH));
    }

    /** The gesture that lifts a piece off any station, from any side of it, whatever the off hand holds: sneaking, with an empty main hand. */
    private static boolean lifting(final Player player) {
        return player.isSecondaryUseActive() && player.getMainHandItem().isEmpty();
    }

    /**
     * A use key pressed on a station by somebody who sneaks. The game passes a block over then when either hand holds anything, so a
     * torch in the off hand would keep the piece where it is. And it goes on asking while the key is down: the press that lifted
     * the piece does nothing more, with the off hand or once the sneak key is let go.
     */
    public static void usedSneaking(final PlayerInteractEvent.RightClickBlock e) {
        final Player player = e.getEntity();
        if (machine(player)) return;
        if (!player.isSecondaryUseActive() || !(e.getLevel().getBlockEntity(e.getPos()) instanceof StationEntity station)) return;
        if (station.stillHeld(player)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.CONSUME);
        } else if (e.getHand() == InteractionHand.MAIN_HAND && e.getUseBlock().isDefault() && lifting(player) && !station.held().isEmpty()) {
            e.setUseBlock(TriState.TRUE);
        }
    }

    /** Lifts what lies here into a free hand or the pack; with no room it stays where it is and the player is told (server). */
    protected final void take(final ServerPlayer player, final StationEntity station) {
        final BlockPos pos = station.getBlockPos();
        if (station.held().isEmpty() || station.stillHeld(player) || !may(player, pos, TouchKind.EXTRACT)) return;
        if (!Hands.room(player)) {
            say(player, Component.translatable("anneal.no_room"));
            return;
        }
        // lifting it off is a word too: what danger it is in goes with it from here
        final Optional<Reading> was = station.reading();
        was.flatMap(Reading::danger).ifPresent(line -> say(player, line));
        final ItemStack out = station.take(player);
        was.filter(Reading::tempered).ifPresent(r -> {
            AnnealSounds.play(player.level(), pos, AnnealSounds.FINISHED, 1, 1);
            say(player, Component.translatable("anneal.temper.finished", out.getHoverName(), Math.round(r.work().shaping().score(r.now()) * 100), r.temperName()));
        });
        Hands.give(player, out);
        lifted(player, pos);
    }

    /** Whether this player may touch the station so; when not, they are told why. */
    public static boolean may(final ServerPlayer player, final BlockPos pos, final TouchKind kind) {
        final Verdict v = HeddleApi.actions().mayTouch(new TouchActor.Player(player), (ServerLevel) player.level(), pos, kind, ASKER);
        v.reason().ifPresent(why -> say(player, why));
        return v.passed();
    }

    /** Above the hotbar, where it does not pile up. */
    public static void say(final ServerPlayer player, final Component line) {
        player.displayClientMessage(line, true);
    }

    /** Whatever takes the block away, what lies on it falls once, as warm as it is. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof StationEntity station && !station.held().isEmpty()) {
            final ItemStack out = station.lifted();
            station.clear();
            StationEntity.fall(level, pos, out);
        }
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
        return level.isClientSide() ? (l, pos, s, entity) -> {
            if (entity instanceof StationEntity station) StationEntity.clientTick(l, pos, station);
        } : null;
    }

    @Override
    protected RenderShape getRenderShape(final BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(final BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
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
        builder.add(FACING);
    }
}
