package dev.acemagex.trellis.core.rules;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** The four seeds a gardener has marked to begin a garden with. A mark takes nothing: the seeds go as the garden begins, which checks everything again. */
public final class SeedMarks {

    public static final int SOCKETS = 4;

    private final String[] marked = new String[SOCKETS];

    /** The species marked there; null for an empty socket. */
    public String at(final int socket) {
        return marked[socket];
    }

    /** Why this species can't be marked in this socket, whose own mark it would replace; null when it can. An empty text is no seed at all. */
    public String why(final int socket, final String species, final Set<String> unlocked, final GardenData data) {
        if (species.isEmpty()) return "trellis.refuse.socket.hand";
        if (!data.species().containsKey(species)) return "trellis.refuse.begin.unknown";
        for (int k = 0; k < SOCKETS; k++) if (k != socket && species.equals(marked[k])) return "trellis.refuse.begin.different";
        return BeginCheck.locked(List.of(species), unlocked, data) ? "trellis.refuse.begin.locked" : null;
    }

    public void mark(final int socket, final String species) {
        marked[socket] = species;
    }

    public void clear(final int socket) {
        marked[socket] = null;
    }

    /** Those marked, by socket. */
    public List<String> all() {
        final List<String> out = new ArrayList<>(SOCKETS);
        for (final String s : marked) if (s != null) out.add(s);
        return out;
    }

    /** Why these can't begin a garden on a board of this size, the player carrying what they carry; null when they can. */
    public String why(final int width, final int depth, final Set<String> unlocked, final Set<String> carried, final GardenData data) {
        final String refused = BeginCheck.check(all(), width, depth, data).refused();
        if (refused != null) return refused;
        if (BeginCheck.locked(all(), unlocked, data)) return "trellis.refuse.begin.locked";
        return carried.containsAll(all()) ? null : "trellis.refuse.begin.seeds";
    }
}
