package dev.acemagex.snag.judge;

import java.util.List;
import java.util.Objects;

/**
 * What a hitch came from, as far as the evidence goes.
 *
 * @param mod     the mod's ID, or null: Minecraft itself for {@code WORKING}, {@code WAITING}, {@code LOCK} and {@code DISK}, unknown for {@code STANDSTILL}, nobody for the rest
 * @param doing   plain words from {@link Known} for what it was doing, or null
 * @param place   plain words for where the game was, or null
 * @param holder  the thread that held the lock, or null
 * @param holderMod the mod whose code that thread ran, or null
 * @param shows   for how much of the time the looks show this, in percent
 * @param looks   how many looks there were
 * @param seen    for {@code UNKNOWN}: who was seen in how many percent of the looks, most first
 */
public record Verdict(Why why, String mod, String doing, String place, String holder, String holderMod, int shows, int looks, List<Seen> seen) {

    public enum Why {
        /** Java stopped everything to clear its memory. */
        MEMORY,
        /** Java stopped all threads at once, and not for its memory. The mod is the one that has it do so all the time. */
        STANDSTILL,
        /** The thread waited for a lock another thread held. */
        LOCK,
        /** The thread waited for another thread's work. */
        WAITING,
        /** The thread waited for the graphics card. */
        CARD,
        /** The thread was in a call to Windows or a library outside Java, and slept there. Only late pictures tell this apart. */
        OUTSIDE,
        /** The thread read or wrote files. */
        DISK,
        /** The thread itself worked for so long. */
        WORKING,
        /** The thread wanted to work and got no processor. */
        STARVED,
        /** A frame limit made the game wait on purpose: no hitch. */
        ON_PURPOSE,
        /** The looks do not agree, or there are too few. */
        UNKNOWN
    }

    /** @param who a mod's ID, or null for Minecraft itself */
    public record Seen(String who, int percent) {
    }

    static Verdict plain(final Why why, final int shows, final int looks) {
        return new Verdict(why, null, null, null, null, null, shows, looks, List.of());
    }

    boolean same(final Verdict other) {
        return why == other.why && Objects.equals(mod, other.mod) && Objects.equals(doing, other.doing) && Objects.equals(holderMod, other.holderMod);
    }
}
