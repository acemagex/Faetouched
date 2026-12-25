package dev.acemagex.anneal.station;

import dev.acemagex.anneal.rules.Burn;
import dev.acemagex.anneal.rules.Burn.Zone;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What a burning bloomery gives off, on the client: a note as its colour turns, a roar while metal forms, sparks while it burns, dark puffs while slag gets in. */
final class BloomeryCues {

    /** What was last seen of a flame: the colour its metal shows at it, {@link Cues#NONE} with no fire. */
    record Seen(int colour) {
        static final Seen NOTHING = new Seen(Cues.NONE);
    }

    private BloomeryCues() {
    }

    static Seen tick(final Level level, final BlockPos pos, final BlockState state, final BloomeryEntity furnace, final Seen seen) {
        final Burn burn = furnace.burn().orElse(null);
        final BloomeryEntity.Rules rules = furnace.rules().orElse(null);
        if (burn == null || rules == null) return Seen.NOTHING;
        final double flame = burn.flame(rules.furnace(), rules.smelt());
        final Zone zone = burn.zone(rules.furnace(), rules.smelt());
        final int colour = rules.metal().index(flame);
        final RandomSource random = level.getRandom();
        if (seen.colour() != Cues.NONE && seen.colour() != colour) play(level, pos, AnnealSounds.COLOUR, 0.6f, Cues.pitch(colour, rules.metal().bands().size()));
        final boolean asleep = burn.starved() || burn.resting(rules.furnace(), rules.smelt());
        if (!asleep || random.nextInt(8) == 0) mouth(level, pos, state, random, new DustParticleOptions(Vec3.fromRGB24(rules.metal().colour(flame)).toVector3f(), asleep ? 0.6f : 1.2f));
        if (asleep) return new Seen(colour);
        switch (zone) {
            case RIGHT -> {
                if (random.nextInt(10) == 0) play(level, pos, AnnealSounds.BLOOMERY_FORMS, 0.8f, 1);
                if (random.nextInt(3) == 0) top(level, pos, random, ParticleTypes.FLAME);
            }
            case WHITE -> {
                if (random.nextInt(3) == 0) top(level, pos, random, ParticleTypes.LAVA);
                if (random.nextInt(10) == 0) play(level, pos, AnnealSounds.SPARKS, 0.8f, 0.9f + random.nextFloat() * 0.3f);
            }
            case DULL -> {
                if (burn.charge().right() > 0 && random.nextInt(4) == 0) top(level, pos, random, ParticleTypes.SMOKE);
            }
        }
        // now and then: a puff each tick hid the flame the smith has to read
        if (burn.burning(rules.smelt()) && random.nextInt(4) == 0) top(level, pos, random, ParticleTypes.LARGE_SMOKE);
        return new Seen(colour);
    }

    /** Before the opening in its front. */
    private static void mouth(final Level level, final BlockPos pos, final BlockState state, final RandomSource random, final ParticleOptions what) {
        final Direction front = state.getValue(BloomeryBlock.FACING);
        final Direction side = front.getClockWise();
        final double aside = (random.nextDouble() - 0.5) * 0.5;
        level.addParticle(what, pos.getX() + 0.5 + front.getStepX() * 0.56 + side.getStepX() * aside, pos.getY() + 0.15 + random.nextDouble() * 0.35,
                pos.getZ() + 0.5 + front.getStepZ() * 0.56 + side.getStepZ() * aside, 0, 0.02, 0);
    }

    private static void top(final Level level, final BlockPos pos, final RandomSource random, final ParticleOptions what) {
        level.addParticle(what, pos.getX() + 0.25 + random.nextDouble() * 0.5, pos.getY() + 1.1, pos.getZ() + 0.25 + random.nextDouble() * 0.5, 0, 0.04, 0);
    }

    private static void play(final Level level, final BlockPos pos, final Supplier<SoundEvent> sound, final float volume, final float pitch) {
        level.playLocalSound(pos, sound.get(), SoundSource.BLOCKS, volume, pitch, false);
    }
}
