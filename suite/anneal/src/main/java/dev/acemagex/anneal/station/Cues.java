package dev.acemagex.anneal.station;

import dev.acemagex.anneal.piece.Reading;
import dev.acemagex.anneal.rules.Metal;
import java.util.Optional;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** What a hot piece gives off beside its colour, on the client: a note as the colour turns, sparks and a crackle while it burns, smoke when little of it is left to lose. */
public final class Cues {

    /** No band seen yet: the first one is not announced. */
    public static final int NONE = -1;

    private Cues() {
    }

    /**
     * One client tick of a piece.
     *
     * @param at   where it is seen
     * @param seen what the last call returned
     * @param size how far its smoke spreads: 1 on a station, less in a small hand
     * @return the colour it has now, for the next call; {@link #NONE} with no piece
     */
    public static int tick(final Level level, final Vec3 at, final double size, final Optional<Reading> reading, final int seen) {
        if (reading.isEmpty()) return NONE;
        final Reading r = reading.get();
        final int bands = r.metal().bands().size();
        // the temper colours of a hard piece are counted on from the glowing ones
        final int colour = r.now().quenched().hard() ? bands + 1 + r.temper() : r.metal().index(r.now().degrees());
        if (seen != NONE && seen != colour) play(level, at, AnnealSounds.COLOUR, 0.5f, colour < bands ? pitch(colour, bands) : pitch(colour - bands, 1 + r.metal().temper().colours().size()));
        final Metal.Band now = r.band();
        final RandomSource random = level.getRandom();
        if (now.burns()) {
            if (random.nextInt(3) == 0) level.addParticle(ParticleTypes.LAVA, at.x, at.y, at.z, 0, 0, 0);
            if (seen != colour && seen != NONE || random.nextInt(12) == 0) play(level, at, AnnealSounds.SPARKS, 0.7f, 0.9f + random.nextFloat() * 0.3f);
        }
        // now and then: a puff each tick hid the piece from the smith who has to save it
        if ((r.burningAway() && now.burns() || r.doomed()) && random.nextInt(4) == 0) {
            level.addParticle(ParticleTypes.LARGE_SMOKE, at.x + spread(random) * size, at.y, at.z + spread(random) * size, 0, 0.05, 0);
        }
        return colour;
    }

    /** From an octave down for the coldest band to an octave up for the hottest. */
    static float pitch(final int band, final int bands) {
        return bands < 2 ? 1 : 0.5f + 1.5f * band / (bands - 1);
    }

    private static double spread(final RandomSource random) {
        return (random.nextDouble() - 0.5) * 0.3;
    }

    private static void play(final Level level, final Vec3 at, final java.util.function.Supplier<net.minecraft.sounds.SoundEvent> sound, final float volume, final float pitch) {
        level.playLocalSound(at.x, at.y, at.z, sound.get(), SoundSource.BLOCKS, volume, pitch, false);
    }
}
