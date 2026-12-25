package dev.acemagex.anneal.station;

import com.mojang.serialization.MapCodec;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.quench.Plunges;
import dev.acemagex.heddle.api.TouchKind;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidUtil;

/** The quench trough: fill it from a bucket, lay a piece over it, use a side to begin the plunge and the top to lift the piece off. */
public final class QuenchTroughBlock extends StationBlock {

    private static final MapCodec<QuenchTroughBlock> CODEC = simpleCodec(QuenchTroughBlock::new);

    public QuenchTroughBlock(final Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new TroughEntity(pos, state);
    }

    @Override
    protected void used(final ServerPlayer player, final StationEntity station, final Direction face) {
        if (!(station instanceof TroughEntity trough)) return;
        if (FluidUtil.getFluidHandler(player.getMainHandItem()).isPresent()) pour(player, trough);
        else if (face == Direction.UP) take(player, station);
        else if (!station.held().isEmpty() && !station.justPressed(player) && may(player, station.getBlockPos(), TouchKind.INTERACT)) laid(player, station);
    }

    @Override
    protected void laid(final ServerPlayer player, final StationEntity station) {
        if (station instanceof TroughEntity trough) Plunges.begin(player, trough);
    }

    @Override
    protected void lifted(final ServerPlayer player, final BlockPos pos) {
        Plunges.end(player, pos);
    }

    /** A press of the attack key: the smith is done here, and the trough can be broken. Not with the line half drawn: that stroke is the only one, and nothing undoes it ({@link Visit#guard} keeps the trough whole). */
    @Override
    protected void attack(final BlockState state, final Level level, final BlockPos pos, final Player player) {
        if (player instanceof ServerPlayer server && !machine(server) && !Visit.drawing(server, pos)) Plunges.end(server, pos);
    }

    /** A bucket, or whatever else holds a fluid, into the trough or out of it. A key held down does it once. */
    private static void pour(final ServerPlayer player, final TroughEntity trough) {
        if (trough.stillHeld(player) || !may(player, trough.getBlockPos(), TouchKind.INTERACT)) return;
        trough.pressed(player);
        final Optional<FluidStack> carried = FluidUtil.getFluidContained(player.getMainHandItem());
        if (carried.isPresent() && TroughEntity.bath(player.level(), carried.get()).isEmpty()) {
            say(player, Component.translatable("anneal.trough.no_bath", carried.get().getHoverName()));
            return;
        }
        if (!FluidUtil.interactWithFluidHandler(player, InteractionHand.MAIN_HAND, trough.tank()) || trough.held().isEmpty()) return;
        // the piece waited for the bath, or has none now
        if (trough.bath().isEmpty()) Plunges.end(player, trough.getBlockPos());
        else Plunges.begin(player, trough);
    }

    /** Why a piece lying here cannot be plunged; empty when it can. */
    public static Optional<Component> refusal(final TroughEntity trough) {
        final Optional<Reading> reading = trough.reading();
        if (reading.isEmpty()) return Optional.of(Component.translatable("anneal.trough.no_piece"));
        final Reading r = reading.get();
        if (r.now().quenched().hard()) return Optional.of(Component.translatable("anneal.trough.hard"));
        if (!r.wantsQuench()) return Optional.of(Component.translatable("anneal.trough.not_forged", r.now().blows(), r.work().shaping().blows()).withStyle(ChatFormatting.GOLD));
        if (trough.bath().isEmpty()) return Optional.of(Component.translatable("anneal.trough.empty").withStyle(ChatFormatting.GOLD));
        return Optional.empty();
    }
}
