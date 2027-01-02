package dev.acemagex.wicket.others;

import dev.acemagex.wicket.doorway.Doorway;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.world.phys.Vec3;

/**
 * Which castles' doors stand in one server's worlds, and who is to be told of them. Every place in here is where the server itself has
 * its players: none of them says where their door stands, or when it goes.
 */
final class Porch {

    /** Nobody makes out a door from farther away than 96 blocks. It is told of from a little farther, and taken back only farther still. */
    static final double TOLD_WITHIN = 100, TAKEN_BACK_FROM = 120;

    /**
     * A player as the server has them in this tick.
     *
     * @param land  the world they are in
     * @param walks they live and can be seen: no door betrays the place of somebody who only watches
     * @param hears their game knows what a door is
     */
    record Person(UUID id, Object land, Vec3 at, boolean walks, boolean hears) {
    }

    /** One message. {@code door} is the same for as long as that door stands. */
    record Word(UUID to, int door, Turn turn, Object land, Vec3 sill, float yaw) {
    }

    private static final class Door {

        private final int id;
        private final Object land;
        private final float yaw;
        /** As its owner's own game reckons it: seen by somebody who walks back. */
        private final Doorway opening;
        private final Set<UUID> told = new HashSet<>();
        private boolean isNew = true;

        private Door(final int id, final Object land, final Vec3 sill, final float yaw) {
            final Doorway c = Doorway.CASTLE;
            this.id = id;
            this.land = land;
            this.yaw = yaw;
            opening = new Doorway(sill, yaw + 180, c.wide(), c.high(), c.deep());
        }

        private Word word(final UUID to, final Turn turn) {
            return new Word(to, id, turn, land, opening.sill(), yaw);
        }

        private boolean isLeftBy(final Person owner) {
            return owner == null || !owner.walks() || !owner.land().equals(land) || opening.away(owner.at()) >= Doorway.NEAR;
        }
    }

    private final Map<UUID, Door> doors = new HashMap<>();
    /** Who has said since they joined that they came by their door. */
    private final Set<UUID> came = new HashSet<>();
    private int ids;

    /**
     * Somebody says that they came by their castle's door, and it stands where they are. That is heard once for each time they join.
     *
     * @param yaw the way they look
     * @return false if there is no door for them
     */
    boolean comes(final Person owner, final float yaw) {
        if (!came.add(owner.id()) || !owner.walks()) return false;
        doors.put(owner.id(), new Door(++ids, owner.land(), owner.at(), yaw));
        return true;
    }

    /** They leave the server. Their door goes with the next tick, also if they are back by then. */
    void leaves(final UUID id) {
        came.remove(id);
    }

    boolean isEmpty() {
        return doors.isEmpty();
    }

    /** Once a tick, with everybody who is on the server. */
    List<Word> tick(final Collection<Person> all) {
        if (doors.isEmpty()) return List.of();
        final Map<UUID, Person> here = new HashMap<>();
        for (final Person p : all) here.put(p.id(), p);
        final List<Word> out = new ArrayList<>();
        for (final Iterator<Map.Entry<UUID, Door>> i = doors.entrySet().iterator(); i.hasNext(); ) {
            final Map.Entry<UUID, Door> e = i.next();
            final UUID owner = e.getKey();
            final Door d = e.getValue();
            d.told.retainAll(here.keySet());
            if (!came.contains(owner) || d.isLeftBy(here.get(owner))) {
                for (final UUID to : d.told) out.add(d.word(to, Turn.GOES));
                i.remove();
                continue;
            }
            for (final Person p : all) {
                // the owner's own game shows them theirs
                if (!p.hears() || p.id().equals(owner)) continue;
                final double away = p.land().equals(d.land) ? p.at().distanceTo(d.opening.sill()) : Double.POSITIVE_INFINITY;
                if (away <= TOLD_WITHIN && d.told.add(p.id())) out.add(d.word(p.id(), d.isNew ? Turn.COMES : Turn.STANDS));
                else if (away > TAKEN_BACK_FROM && d.told.remove(p.id())) out.add(d.word(p.id(), Turn.OUT_OF_SIGHT));
            }
            d.isNew = false;
        }
        return out;
    }
}
