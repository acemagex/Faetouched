package dev.acemagex.cantrip.client;

import dev.acemagex.cantrip.cast.BoltLead;
import dev.acemagex.cantrip.cast.SpellShape;
import dev.acemagex.cantrip.staff.CantripItems;
import dev.acemagex.cantrip.staff.PartsValue;
import dev.acemagex.cantrip.world.Aim;
import dev.acemagex.cantrip.world.Shows;
import dev.acemagex.cantrip.world.SpellBolt;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/** The bolts of this player's own presses, each drawn as the button goes down (0.10.0): an entity of this client's alone, in
 *  whose place the server's is not drawn while it is there ({@link BoltLead} says where it is, and how long). */
final class Ghosts {

    private static final class Flight {
        final SpellBolt.Press of;
        final ClientLevel level;
        final BoltLead lead;
        /** Drawn; gone once it is spent. */
        final SpellBolt ours;
        @Nullable SpellBolt theirs;
        private final Set<UUID> met = new HashSet<>();
        private int through;

        Flight(final SpellBolt.Press of, final ClientLevel level, final BoltLead lead, final SpellBolt ours, final int through) {
            this.of = of;
            this.level = level;
            this.lead = lead;
            this.ours = ours;
            this.through = through;
        }

        /** As the server's bolt goes: through so many creatures and into the next, or a block. */
        private Vec3 stop(final LocalPlayer p, final Vec3 from, final Vec3 to) {
            final Vec3 way = to.subtract(from);
            if (way.lengthSqr() < 1.0E-9) return to;
            final Vec3 dir = way.normalize();
            final Vec3 wall = Aim.toBlock(level, from, dir, way.length()).at();
            for (final Aim.Met m : Aim.along(level, p, from, wall, Aim.ASSIST)) {
                if (met.add(m.creature().getUUID()) && through-- <= 0) return from.add(dir.scale(m.distance()));
            }
            return wall.distanceToSqr(to) < 1.0E-9 ? to : wall;
        }

        /** Whether it is still there. */
        boolean tick(final LocalPlayer p) {
            final Optional<Vec3> there = theirs == null || theirs.isRemoved() ? Optional.empty() : Optional.of(theirs.position());
            final BoltLead.State s = lead.tick(ours.getDeltaMovement(), there, (a, b) -> stop(p, a, b));
            if (s == BoltLead.State.FLYING) ours.setPos(lead.at());
            else ours.discard();
            return s != BoltLead.State.OVER;
        }
    }

    private static final List<Flight> FLIGHTS = new ArrayList<>();
    /** Below 0, where no server's entity is: the game takes away the one that has the ID of one that is added. */
    private static int nextId = -1_000_000;

    private Ghosts() {
    }

    /** A press has let these bolts go. The first step is taken now, as the server takes its own. */
    static void shoot(final LocalPlayer p, final int press, final SpellShape s, final ResourceLocation spell, final Vec3 eye, final Vec3 way, final Shows.Hues hues) {
        if (!ClientConfig.BOLTS_AT_ONCE.get() || !(p.level() instanceof ClientLevel level)) return;
        final PartsValue parts = CantripItems.sentParts();
        for (int i = 0; i < s.count(); i++) {
            final SpellBolt b = SpellBolt.drawn(level, p, eye, SpellShape.fan(way, i, s.count(), s.spread()).scale(SpellShape.pace(s.speed())), s.falls(),
                    Shows.bolt(spell, parts.look(spell), parts.cut(spell)), hues, spell);
            final Flight f = new Flight(new SpellBolt.Press(press, i), level, new BoltLead(eye, s.range()), b, s.pierce());
            FLIGHTS.add(f);
            f.tick(p);
            if (f.lead.state() != BoltLead.State.FLYING) continue;                          // it met something at arm's length
            add(level, b);
        }
    }

    /** Puts an entity of this client's alone into its level. */
    static void add(final ClientLevel level, final Entity e) {
        e.setId(nextId--);
        e.setOldPosAndRot();
        level.addEntity(e);
    }

    static void answered(final int press, final boolean cast) {
        for (final Flight f : FLIGHTS) if (f.of.number() == press) f.lead.answered(cast);
    }

    /** Whether the server's bolt is one of these, and so is drawn already. */
    static boolean covers(final SpellBolt b) {
        if (FLIGHTS.isEmpty() || b.press().number() == 0 || !b.by(Minecraft.getInstance().player)) return false;
        for (final Flight f : FLIGHTS) {
            if (f.of.equals(b.press())) {
                f.theirs = b;
                return true;
            }
        }
        return false;
    }

    /** After the level's own tick, so that the server's bolts have moved. */
    static void tick() {
        final LocalPlayer p = Minecraft.getInstance().player;
        final boolean still = p != null && !p.level().tickRateManager().runsNormally();     // /tick freeze: they hang, but one refused is gone
        FLIGHTS.removeIf(f -> {
            if (p != null && p.level() == f.level && (still ? f.lead.state() != BoltLead.State.OVER : f.tick(p))) return false;
            f.ours.discard();
            return true;
        });
    }

    static void clear() {
        FLIGHTS.forEach(f -> f.ours.discard());
        FLIGHTS.clear();
    }
}
