package dev.acemagex.anneal.station;

import com.mojang.serialization.MapCodec;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.strike.Visits;
import dev.acemagex.heddle.api.TouchKind;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The smith's anvil: lay a piece on it, strike it with a hammer in the main hand (the attack key, one blow a press), use it to lift the
 * piece off. A pattern in the main hand is stood at its foot, and says what a blank becomes here; one picked on a board nearby shows there as a copy.
 */
public final class SmithsAnvilBlock extends StationBlock {

    private static final MapCodec<SmithsAnvilBlock> CODEC = simpleCodec(SmithsAnvilBlock::new);
    /** The game's own anvil, whose model stands in for this one's. */
    private static final VoxelShape ALONG_Z = Shapes.or(Block.box(2, 0, 2, 14, 4, 14), Block.box(4, 4, 3, 12, 5, 13), Block.box(6, 5, 4, 10, 10, 12), Block.box(3, 10, 0, 13, 16, 16));
    private static final VoxelShape ALONG_X = Shapes.or(Block.box(2, 0, 2, 14, 4, 14), Block.box(3, 4, 4, 13, 5, 12), Block.box(4, 5, 6, 12, 10, 10), Block.box(0, 10, 3, 16, 16, 13));

    public SmithsAnvilBlock(final Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new AnvilEntity(pos, state);
    }

    @Override
    protected VoxelShape getShape(final BlockState state, final BlockGetter level, final BlockPos pos, final CollisionContext context) {
        return state.getValue(FACING).getAxis() == Direction.Axis.Z ? ALONG_Z : ALONG_X;
    }

    /** A pattern in the main hand goes to the anvil's foot before any piece in the other hand, and the one that stood there comes back. */
    @Override
    protected boolean feeds(final ServerPlayer player, final StationEntity station) {
        final ItemStack stack = player.getMainHandItem();
        if (!(station instanceof AnvilEntity anvil) || stack.isEmpty() || !AnnealData.server().isPattern(stack.getItem())) return false;
        final BlockPos pos = anvil.getBlockPos();
        if (anvil.stillHeld(player) || !may(player, pos, TouchKind.INSERT)) return true;
        anvil.settle();
        final ItemStack old = anvil.own();
        // the same one picked on a board gives way too: this one stands here itself
        if (!ItemStack.isSameItemSameComponents(old, stack)) {
            // the hand it leaves is room enough, unless there are more of them in it
            if (!old.isEmpty() && stack.getCount() > 1 && !Hands.room(player)) {
                say(player, Component.translatable("anneal.pattern.no_room"));
                return true;
            }
            anvil.setPattern(stack.split(1), side(player, pos));
            if (!old.isEmpty()) Hands.give(player, old);
            AnnealSounds.play(player.level(), pos, AnnealSounds.PATTERN, 0.6f, 1);
        }
        anvil.pressed(player);
        say(player, anvil.pattern().getHoverName());
        return true;
    }

    /** The side of the anvil a player stands on. */
    static Direction side(final Player player, final BlockPos pos) {
        final Vec3 from = player.position().subtract(pos.getBottomCenter());
        return Direction.getNearest(from.x, 0, from.z);
    }

    @Override
    protected boolean fuels(final Player player, final StationEntity station) {
        if (!AnnealData.client().isPattern(player.getMainHandItem().getItem())) return false;
        station.pressed(player);
        return true;
    }

    /** The piece, or with none here the pattern at its foot. */
    @Override
    protected void lift(final ServerPlayer player, final StationEntity station) {
        if (!station.held().isEmpty() || !(station instanceof AnvilEntity anvil)) {
            super.lift(player, station);
            return;
        }
        if (anvil.stillHeld(player) || !may(player, anvil.getBlockPos(), TouchKind.EXTRACT)) return;
        anvil.pressed(player);
        // the gesture is an empty main hand
        Hands.give(player, anvil.takePattern());
        AnnealSounds.play(player.level(), anvil.getBlockPos(), AnnealSounds.PATTERN, 0.6f, 1.2f);
    }

    /** Whatever takes the block away, its pattern falls once, beside the piece. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof AnvilEntity anvil) StationEntity.fall(level, pos, anvil.takePattern());
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected void used(final ServerPlayer player, final StationEntity station, final Direction face) {
        take(player, station);
    }

    /** A plate's smith is told the one thing they could not see. */
    @Override
    protected void laid(final ServerPlayer player, final StationEntity station) {
        if (station instanceof AnvilEntity anvil && anvil.plate().isPresent() && station.reading().flatMap(Reading::danger).isEmpty()) {
            say(player, Component.translatable("anneal.plate.turn"));
        }
    }

    @Override
    protected void lifted(final ServerPlayer player, final BlockPos pos) {
        Visits.end(player, pos);
    }

    /** A press of the attack key: a blow with a hammer; with anything else the smith is done here, and the anvil can be broken. */
    @Override
    protected void attack(final BlockState state, final Level level, final BlockPos pos, final Player player) {
        if (!(player instanceof ServerPlayer server) || machine(server)) return;
        if (player.getMainHandItem().is(AnnealItems.HAMMERS)) Visits.strike(server, pos);
        else Visits.end(server, pos);
    }

    /** A hammer never wears the anvil away. */
    @Override
    protected float getDestroyProgress(final BlockState state, final Player player, final BlockGetter level, final BlockPos pos) {
        return player.getMainHandItem().is(AnnealItems.HAMMERS) ? 0 : super.getDestroyProgress(state, player, level, pos);
    }
}
