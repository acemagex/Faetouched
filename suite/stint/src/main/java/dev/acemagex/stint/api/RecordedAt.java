package dev.acemagex.stint.api;

import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.Vec3;

/**
 * Where the work stands whose acts are kept or played (0.25.0). A recording holds every place as if its target stood at the world's
 * origin, unturned, so it can be played at any other. Only Stint implements it.
 */
public interface RecordedAt {

    /** The target's block, a tall piece's lower one. */
    BlockPos origin();

    /** How the target there is turned from the way recordings are written. */
    Rotation turn();

    /** A point of the world, as a recording holds it. */
    Vec3 in(Vec3 world);

    /** A point of a recording, in the world here. */
    Vec3 out(Vec3 kept);

    /** The number of a thing that several acts share, the same object each time: one stroke's tally. */
    int number(Object shared);

    /** The thing of that number again: made at its first act, and the same for each later one. */
    <T> T shared(int number, Class<T> type, Supplier<T> make);
}
