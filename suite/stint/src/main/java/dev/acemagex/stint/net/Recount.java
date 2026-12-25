package dev.acemagex.stint.net;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * What a player holds after a change of dimension (0.16.1), from what they held and what is still watched.
 *
 * @param gone  held before and watched no longer: the player is told to forget it
 * @param fresh watched and not held before: the player is sent it
 */
record Recount(Set<String> gone, Set<String> fresh) {

    /** Both maps: identity key -> how many of the record's chunks the player has, as {@link Sender} counts them. */
    static Recount of(final Map<String, Integer> before, final Map<String, Integer> watched) {
        final Set<String> gone = new HashSet<>(before.keySet());
        gone.removeAll(watched.keySet());
        final Set<String> fresh = new HashSet<>(watched.keySet());
        fresh.removeAll(before.keySet());
        return new Recount(gone, fresh);
    }
}
