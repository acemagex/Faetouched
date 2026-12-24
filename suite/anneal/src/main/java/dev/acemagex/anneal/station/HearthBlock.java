package dev.acemagex.anneal.station;

import com.mojang.serialization.MapCodec;
import dev.acemagex.anneal.data.AnnealData;
import dev.acemagex.anneal.piece.AnnealItems;
import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.station.BloomeryEntity.Laid;
import dev.acemagex.heddle.api.TouchKind;
import java.util.Optional;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;

/** The forge hearth: lay fuel and a piece in it, use a side to pull the bellows, use the top to lift the piece out. Its fire is lit as long as it has fuel. */
public final class HearthBlock extends StationBlock {

    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final MapCodec<HearthBlock> CODEC = simpleCodec(HearthBlock::new);

    public HearthBlock(final Properties properties) {
        super(properties);
        registerDefaultState(defaultBlockState().setValue(LIT, false));
    }

    @Override
    protected void createBlockStateDefinition(final StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(LIT);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new HearthEntity(pos, state);
    }

    /** On the server for its fuel. */
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(final Level level, final BlockState state, final BlockEntityType<T> type) {
        if (level.isClientSide()) return super.getTicker(level, state, type);
        return createTickerHelper(type, AnnealBlocks.HEARTH.get(), HearthEntity::tick);
    }

    /** The main hand's fuel goes in before a piece in the other hand, for as long as the key is down. The key that laid the last one does nothing more. */
    @Override
    protected boolean feeds(final ServerPlayer player, final StationEntity station) {
        if (!(station instanceof HearthEntity hearth)) return false;
        final ItemStack stack = player.getMainHandItem();
        final boolean feeding = hearth.feeding(player);
        if (AnnealItems.workable(AnnealData.server(), stack) || !hearth.fuelByHand(stack)) return feeding;
        if (!feeding && hearth.stillHeld(player) || !may(player, hearth.getBlockPos(), TouchKind.INSERT)) return true;
        hearth.feeds(player);
        fuelled(player, hearth, stack);
        return true;
    }

    /** Without it, a stack of logs whose key is held on while the player begins to sneak would be built with beside the hearth. */
    @Override
    protected boolean fuels(final Player player, final StationEntity station) {
        final ItemStack stack = player.getMainHandItem();
        if (!(station instanceof HearthEntity hearth) || AnnealItems.workable(AnnealData.client(), stack) || !hearth.fuelByHand(stack)) return false;
        hearth.feeds(player);
        return true;
    }

    /** It feeds the fire, as a hopper may, one fuel a click. No press is noted for it: it may carry its owner's ID, and their key may be down. */
    @Override
    protected void worked(final ServerPlayer machine, final StationEntity station) {
        final ItemStack stack = machine.getMainHandItem();
        if (station instanceof HearthEntity hearth && hearth.fuelByHand(stack) && may(machine, hearth.getBlockPos(), TouchKind.INSERT)) fuelled(machine, hearth, stack);
    }

    private static void fuelled(final ServerPlayer player, final HearthEntity hearth, final ItemStack stack) {
        hearth.advance();
        final Laid came = hearth.layFuel(stack, player);
        if (came == Laid.LAID) AnnealSounds.play(player.level(), hearth.getBlockPos(), AnnealSounds.LAID, 0.6f, 0.8f);
        else say(player, Component.translatable(came.key));
    }

    @Override
    protected void laid(final ServerPlayer player, final StationEntity station) {
        // a danger it is in has been said just now, and goes before this
        if (station instanceof HearthEntity hearth && hearth.lasts() <= 0 && hearth.reading().flatMap(Reading::danger).isEmpty()) say(player, Component.translatable("anneal.hearth.no_fuel"));
    }

    /** The piece, or with none here the fuel that lies ready. */
    @Override
    protected void lift(final ServerPlayer player, final StationEntity station) {
        if (!station.held().isEmpty() || !(station instanceof HearthEntity hearth)) {
            super.lift(player, station);
            return;
        }
        if (hearth.stillHeld(player) || !may(player, hearth.getBlockPos(), TouchKind.EXTRACT)) return;
        if (!Hands.room(player)) {
            say(player, Component.translatable("anneal.no_room"));
            return;
        }
        hearth.pressed(player);
        Hands.give(player, hearth.takeFuel());
        AnnealSounds.play(player.level(), hearth.getBlockPos(), AnnealSounds.LAID, 0.6f, 1.2f);
    }

    /** Whatever takes the block away, its fuel falls once, beside the piece. */
    @Override
    protected void onRemove(final BlockState state, final Level level, final BlockPos pos, final BlockState next, final boolean moving) {
        if (!state.is(next.getBlock()) && !level.isClientSide() && level.getBlockEntity(pos) instanceof HearthEntity hearth) StationEntity.fall(level, pos, hearth.takeFuel());
        super.onRemove(state, level, pos, next, moving);
    }

    @Override
    protected void used(final ServerPlayer player, final StationEntity station, final Direction face) {
        if (face == Direction.UP) take(player, station);
        else if (station instanceof HearthEntity hearth && !hearth.justPressed(player) && may(player, station.getBlockPos(), TouchKind.INTERACT)) pull(player, hearth);
    }

    private static void pull(final ServerPlayer player, final HearthEntity hearth) {
        final ServerLevel level = player.serverLevel();
        final BlockPos pos = hearth.getBlockPos();
        switch (hearth.pull()) {
            case NOTHING -> { }
            case UNKNOWN -> Optional.ofNullable(hearth.held().get(AnnealItems.PIECE_STATE.get()))
                    .ifPresent(state -> say(player, Component.translatable("anneal.piece.unknown", state.work().toString()).withStyle(ChatFormatting.RED)));
            case STARVED -> say(player, Component.translatable("anneal.hearth.no_fuel"));
            case PULLED -> {
                AnnealSounds.play(level, pos, AnnealSounds.BELLOWS, 0.8f, 1);
                level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 1.05, pos.getZ() + 0.5, 6, 0.25, 0.05, 0.25, 0.02);
                hearth.reading().flatMap(r -> r.danger()).ifPresent(line -> say(player, line));
            }
            case BURNT_AWAY -> {
                AnnealSounds.play(level, pos, AnnealSounds.RUINED, 1, 1);
                level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 12, 0.2, 0.05, 0.2, 0);
                say(player, Component.translatable("anneal.lost.burnt").withStyle(ChatFormatting.RED));
            }
        }
    }

    /** Higher flames while the bellows' air is in it; none once it is out. */
    @Override
    public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
        if (!state.getValue(LIT)) return;
        final double extra = level.getBlockEntity(pos) instanceof HearthEntity hearth ? hearth.extra() : 0;
        final int flames = 1 + (int) (extra / 60);
        for (int i = 0; i < flames; i++) {
            level.addParticle(ParticleTypes.FLAME, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.02, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.01 + extra / 10_000, 0);
        }
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.03, 0);
    }
}
