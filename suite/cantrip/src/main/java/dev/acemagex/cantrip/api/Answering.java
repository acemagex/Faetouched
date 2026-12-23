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

    /** Whose bolt or blow it is, where they are in this level. */
    Optional<LivingEntity> by();

    /** Which way it came, of length 1: a bolt's way, or from whoever struck to the creature. Zero where nobody can say. */
    Vec3 way();

    /** What it took off the creature's health; 0 for a bolt that has not struck. */
    double dealt();

    /** A place on the ground at or under this one where the creature's body fits, dry and in a loaded chunk. */
    Optional<Vec3> room(Vec3 at);

    /** Puts the creature there at once, as an ender pearl would; false where another mod forbids it. */
    boolean put(Vec3 at);
}
