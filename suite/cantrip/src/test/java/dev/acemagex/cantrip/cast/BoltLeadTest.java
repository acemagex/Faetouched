package dev.acemagex.cantrip.cast;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.cast.BoltLead.State;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.BinaryOperator;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** A bolt drawn at the press, against a server's bolt that comes some ticks after it: along +x from the origin, 1.5 a tick. */
class BoltLeadTest {

    private static final Vec3 WAY = new Vec3(1.5, 0, 0);
    private static final BinaryOperator<Vec3> FREE = (a, b) -> b;

    private static Vec3 at(final double x) {
        return new Vec3(x, 0, 0);
    }

    /** Something in the way at this distance. */
    private static BinaryOperator<Vec3> wall(final double x) {
        return (a, b) -> b.x >= x && a.x <= x ? at(x) : b;
    }

    /** Where the server's bolt is seen at this tick of ours, if it was let go {@code behind} ticks after it. */
    private static Optional<Vec3> theirs(final int tick, final int behind) {
        return tick <= behind ? Optional.empty() : Optional.of(WAY.scale(tick - behind));
    }

    @Test
    void itFliesByItselfUntilTheServersComes() {
        final BoltLead b = new BoltLead(Vec3.ZERO, 32);
        assertEquals(State.FLYING, b.tick(WAY, Optional.empty(), FREE));
        b.tick(WAY, Optional.empty(), FREE);
        assertEquals(at(3), b.at());
    }

    /** At any delay: it never stands still and never goes back, and ends where the server's is. */
    @Test
    void itFallsBackToTheServersWithoutALeap() {
        for (int behind = 0; behind <= 8; behind++) {
            final BoltLead b = new BoltLead(Vec3.ZERO, 200);
            double was = 0;
            final List<Double> steps = new ArrayList<>();
            for (int t = 1; t <= 40; t++) {
                assertEquals(State.FLYING, b.tick(WAY, theirs(t, behind), FREE));
                steps.add(b.at().x - was);
                was = b.at().x;
            }
            for (final double s : steps) assertTrue(s >= 0.75 - 1.0E-9 && s <= 1.5 + 1.0E-9, behind + " behind: " + steps);
            assertEquals(1.5 * (40 - behind), b.at().x, 1.0E-6, behind + " behind");
            assertEquals(1.5 * behind / 0.75, steps.stream().filter(s -> s < 1.5 - 1.0E-9).count(), 1.01, behind + " behind: " + steps);
        }
    }

    /** The game sends no motion above 3.9 a tick, and a place every tenth: a faster bolt is seen to go at that, then to leap on. */
    @Test
    void oneFasterThanTheGameSendsNeverGoesBack() {
        for (final double speed : new double[] {5, 8, 10}) {
            final Vec3 way = new Vec3(speed, 0, 0);
            final BoltLead b = new BoltLead(Vec3.ZERO, 1000);
            double was = 0;
            double seen = 0;
            for (int t = 1; t <= 60; t++) {
                final int of = t - 4;
                if (of > 0) seen = of % 10 == 0 ? of * speed : seen + 3.9;
                b.tick(way, of > 0 ? Optional.of(at(seen)) : Optional.empty(), FREE);
                assertTrue(b.at().x - was >= 1.95 - 1.0E-9, speed + " a tick: from " + was + " to " + b.at().x + " at " + t);
                was = b.at().x;
            }
            assertEquals(seen, was, 1.0E-6, speed + " a tick");
        }
    }

    @Test
    void oneThatFellBehindTheServersCatchesUp() {
        final BoltLead b = new BoltLead(Vec3.ZERO, 200);
        b.tick(WAY, Optional.of(at(6)), FREE);
        assertEquals(at(2.25), b.at());
        for (int t = 1; t < 10; t++) b.tick(WAY, Optional.of(at(6 + 1.5 * t)), FREE);
        assertEquals(at(6 + 1.5 * 9), b.at());
    }

    /** What it meets here is not hit yet: it is gone from sight, and the server's too, until that one has struck. */
    @Test
    void whatItMeetsIsWhereItWaitsForTheServers() {
        final BoltLead b = new BoltLead(Vec3.ZERO, 32);
        assertEquals(State.FLYING, b.tick(WAY, Optional.empty(), wall(4)));
        assertEquals(State.FLYING, b.tick(WAY, Optional.empty(), wall(4)));
        assertEquals(State.SPENT, b.tick(WAY, Optional.empty(), wall(4)));
        assertEquals(at(4), b.at());
        for (int t = 4; t <= 6; t++) assertEquals(State.SPENT, b.tick(WAY, theirs(t, 3), wall(4)));
        assertEquals(State.OVER, b.tick(WAY, Optional.empty(), wall(4)), "struck: the server's is gone");
    }

    @Test
    void theServersThatMissedWhatOursMetIsSeenAgainPastIt() {
        final BoltLead b = new BoltLead(Vec3.ZERO, 32);
        while (b.state() == State.FLYING) b.tick(WAY, Optional.empty(), wall(4));
        final List<Double> hidden = new ArrayList<>();
        for (int t = 1; b.tick(WAY, Optional.of(WAY.scale(t)), wall(4)) == State.SPENT; t++) hidden.add(1.5 * t);
        assertEquals(List.of(1.5, 3.0, 4.5, 6.0), hidden, "to 4 and two ticks' way past it, which is 7");
    }

    @Test
    void itsWayEndsWhereItsRangeDoes() {
        final BoltLead b = new BoltLead(Vec3.ZERO, 4);
        b.tick(WAY, Optional.empty(), FREE);
        b.tick(WAY, Optional.empty(), FREE);
        assertEquals(State.SPENT, b.tick(WAY, Optional.empty(), FREE));
        assertEquals(4, b.at().x, 1.0E-9);
    }

    @Test
    void aPressTheServerRefusedOrKeptIsGoneAtOnce() {
        final BoltLead b = new BoltLead(Vec3.ZERO, 32);
        b.tick(WAY, Optional.empty(), FREE);
        b.answered(false);
        assertEquals(State.OVER, b.state());
        assertEquals(State.OVER, b.tick(WAY, Optional.of(at(1.5)), FREE), "and stays so");
    }

    /** A stream that is let go says so by its press, while its first bolt still flies. */
    @Test
    void theEndOfAStreamEndsNoBoltOfIt() {
        final BoltLead b = new BoltLead(Vec3.ZERO, 200);
        b.answered(true);
        for (int t = 1; t <= 6; t++) b.tick(WAY, theirs(t, 3), FREE);
        final Vec3 was = b.at();
        b.answered(false);
        assertEquals(State.FLYING, b.state());
        assertEquals(State.FLYING, b.tick(WAY, theirs(7, 3), FREE));
        assertTrue(b.at().x > was.x, "and it goes on");
    }

    /** One that struck as it was let go is never seen here. */
    @Test
    void aBoltThatNeverComesIsWaitedForAShortWhile() {
        final BoltLead cast = new BoltLead(Vec3.ZERO, 200);
        cast.answered(true);
        for (int t = 1; t <= 5; t++) assertEquals(State.FLYING, cast.tick(WAY, Optional.empty(), FREE), "tick " + t);
        assertEquals(State.OVER, cast.tick(WAY, Optional.empty(), FREE));
        final BoltLead come = new BoltLead(Vec3.ZERO, 200);
        come.answered(true);
        for (int t = 1; t <= 20; t++) assertEquals(State.FLYING, come.tick(WAY, theirs(t, 4), FREE), "a control: one that came");
        final BoltLead lost = new BoltLead(Vec3.ZERO, 1_000);
        int n = 0;
        while (lost.tick(WAY, Optional.empty(), FREE) != State.OVER) n++;
        assertEquals(HandCount.LOST, n, "no answer at all");
    }

    @Test
    void aFanIsLevelAndEvenAboutItsMiddle() {
        final Vec3 z = new Vec3(0, 0, 1);
        assertEquals(z, SpellShape.fan(z, 0, 1, 8));
        final Vec3 a = SpellShape.fan(z, 0, 3, 8);
        final Vec3 c = SpellShape.fan(z, 2, 3, 8);
        assertEquals(z, SpellShape.fan(z, 1, 3, 8));
        assertEquals(-a.x, c.x, 1.0E-9);
        assertEquals(Math.sin(Math.toRadians(8)), Math.abs(c.x), 1.0E-9);
        assertEquals(0, a.y, 1.0E-9);
        assertEquals(1, SpellShape.fan(new Vec3(0, 1, 0), 0, 2, 10).length(), 1.0E-9, "straight up, where there is no side");
    }
}
