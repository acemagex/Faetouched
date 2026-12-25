package dev.acemagex.cantrip.api;

import java.util.Optional;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/**
 * What a {@link SpeciesBehaviour} answers to, and what it may do.
 *
 * <p><b>Implemented by Cantrip only;</b> may gain methods in any release.
 */
public interface Answering {

    /** The creature that answers. */
    LivingEntity creature();

    ServerLevel level();

    RandomSource random();

    /** Whose bolt or blow it is, where they are in this level; for a summon's own blow, the summon. */
    Optional<LivingEntity> by();

    /** Which way it came, of length 1: a bolt's way, or from whoever struck to the creature. Zero where nobody can say. */
    Vec3 way();

    /** What it took off the creature's health; 0 for a bolt that has not struck. */
    double dealt();

    /** A place on the ground at or under this one where the creature's body fits, dry and in a loaded chunk. */
    Optional<Vec3> room(Vec3 at);

    /** Puts the creature there at once, as an ender pearl would; false where another mod forbids it, and for one that is
     *  {@link #driven}. */
    boolean put(Vec3 at);

    /** Whether another mod's mind drives the creature (an Instinct tree), which alone may move it. */
    boolean driven();

    /**
     * Tells the mind that drives the creature a word, and takes it back after so many ticks (20 to 1200), over a save too. A
     * mind far from every player may look at its words only twice a second.
     *
     * @return false for a creature that no such mind drives
     */
    boolean tell(String word, int ticks);
}
