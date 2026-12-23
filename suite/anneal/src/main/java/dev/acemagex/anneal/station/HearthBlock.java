package dev.acemagex.anneal.station;

import com.mojang.serialization.MapCodec;
import dev.acemagex.anneal.piece.AnnealItems;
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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** The forge hearth: lay a piece in it, use a side to pull the bellows, use the top to lift the piece out. Its fire is always lit. */
public final class HearthBlock extends StationBlock {

    private static final MapCodec<HearthBlock> CODEC = simpleCodec(HearthBlock::new);

    public HearthBlock(final Properties properties) {
        super(properties);
    }

    @Override
    protected MapCodec<? extends BaseEntityBlock> codec() {
        return CODEC;
    }

    @Override
    public BlockEntity newBlockEntity(final BlockPos pos, final BlockState state) {
        return new HearthEntity(pos, state);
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

    /** Higher flames while the bellows' air is in it. */
    @Override
    public void animateTick(final BlockState state, final Level level, final BlockPos pos, final RandomSource random) {
        final double extra = level.getBlockEntity(pos) instanceof HearthEntity hearth ? hearth.extra() : 0;
        final int flames = 1 + (int) (extra / 60);
        for (int i = 0; i < flames; i++) {
            level.addParticle(ParticleTypes.FLAME, pos.getX() + 0.2 + random.nextDouble() * 0.6, pos.getY() + 1.02, pos.getZ() + 0.2 + random.nextDouble() * 0.6, 0, 0.01 + extra / 10_000, 0);
        }
        if (random.nextInt(4) == 0) level.addParticle(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5, 0, 0.03, 0);
    }
}
