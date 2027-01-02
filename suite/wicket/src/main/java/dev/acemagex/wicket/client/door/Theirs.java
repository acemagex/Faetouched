package dev.acemagex.wicket.client.door;

import dev.acemagex.wicket.others.DoorSeen;
import dev.acemagex.wicket.others.Turn;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** The doors that others came by, as the server tells of them. To look at only. */
final class Theirs {

    /** No server has so many players who have just come. */
    private static final int MOST = 200;
    /** A door that stood before the player came near is there whole at once. */
    private static final long LONG_AGO_NS = 60_000_000_000L;

    /** By the server's own number for them. */
    private static final Map<Integer, Held> DOORS = new HashMap<>();

    private record Held(ResourceKey<Level> land, Beyond.Standing door) {
    }

    private Theirs() {
    }

    static void hears(final DoorSeen m) {
        final long now = Util.getNanos();
        final Held h = DOORS.get(m.door());
        switch (m.turn()) {
            case COMES, STANDS -> {
                if (h == null && DOORS.size() < MOST) DOORS.put(m.door(), new Held(m.land(), new Beyond.Standing(Stands.nextId(), m.sill(), m.yaw(), false, false, m.turn() == Turn.COMES ? now : now - LONG_AGO_NS)));
            }
            case GOES -> {
                if (h != null && !h.door().goes()) DOORS.put(m.door(), new Held(h.land(), new Beyond.Standing(h.door().id(), h.door().sill(), h.door().yaw(), false, true, now)));
            }
            case OUT_OF_SIGHT -> DOORS.remove(m.door());
        }
    }

    /** The player's own, and then whichever of these stand in this land. */
    static List<Beyond.Standing> with(final List<Beyond.Standing> own, final ClientLevel level) {
        if (DOORS.isEmpty() || level == null) return own;
        final long now = Util.getNanos();
        DOORS.values().removeIf(h -> h.door().goes() && now - h.door().since() > Stands.VANISHES_NS);
        final List<Beyond.Standing> all = new ArrayList<>(own);
        for (final Held h : DOORS.values()) if (h.land().equals(level.dimension())) all.add(h.door());
        return all;
    }

    static void forget() {
        DOORS.clear();
    }
}
