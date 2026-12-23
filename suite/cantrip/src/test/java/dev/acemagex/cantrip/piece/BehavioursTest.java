package dev.acemagex.cantrip.piece;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.cantrip.TestEnv;
import dev.acemagex.cantrip.api.Answering;
import dev.acemagex.cantrip.api.RegisterCantripEvent;
import dev.acemagex.cantrip.api.SpeciesBehaviour;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** Which side of a creature turns bolts and where they go, where a blink may end, and who may add a behaviour. */
class BehavioursTest {

    private static final Vec3 SOUTH = new Vec3(0, 0, 1);
    private static final Vec3 NORTH = new Vec3(0, 0, -1);
    private static final Vec3 EAST = new Vec3(1, 0, 0);

    private static void near(final Vec3 wanted, final Vec3 got, final String what) {
        assertTrue(wanted.distanceTo(got) < 1.0E-6, what + ": wanted " + wanted + ", got " + got);
    }

    @Test
    void aSideIsAsWideAsItsArc() {
        assertTrue(Behaviours.faces(90, SOUTH, NORTH), "straight at its front");
        assertFalse(Behaviours.faces(90, SOUTH, SOUTH), "from behind");
        assertTrue(Behaviours.faces(360, SOUTH, SOUTH), "all round");
        assertFalse(Behaviours.faces(90, SOUTH, EAST), "from the side");
        assertTrue(Behaviours.faces(180, SOUTH, EAST), "from the very side of a half");
        assertTrue(Behaviours.faces(90, SOUTH, Behaviours.turned(NORTH, 44, true)));
        assertFalse(Behaviours.faces(90, SOUTH, Behaviours.turned(NORTH, 46, false)));
        assertTrue(Behaviours.faces(90, SOUTH, new Vec3(0, -5, -1)), "from above the front: seen from above");
        assertFalse(Behaviours.faces(359, SOUTH, new Vec3(0, -1, 0)), "from straight above, at no side");
        assertTrue(Behaviours.faces(360, SOUTH, new Vec3(0, -1, 0)), "unless it is all round");
    }

    @Test
    void aTurnedWayKeepsItsLengthAndItsRise() {
        near(EAST, Behaviours.turned(SOUTH, 90, true), "to the left of south");
        near(EAST.scale(-1), Behaviours.turned(SOUTH, 90, false), "to the right of it");
        near(new Vec3(-3, 2, -4), Behaviours.turned(new Vec3(3, 2, 4), 180, true), "sent back");
    }

    @Test
    void aBlinkGoesToTheFarSideOfWhoeverStruck() {
        final RandomSource random = RandomSource.create(5);
        final Behaviours.Blinking s = new Behaviours.Blinking(8, 3, Optional.empty(), 40);
        double nearest = 99;
        double furthest = 0;
        boolean anySide = false;
        for (int i = 0; i < 1000; i++) {
            final Vec3 to = Behaviours.away(new Vec3(0, -0.7, 0.7), s, random);
            assertEquals(0, to.y, 1.0E-9, "on the flat");
            assertTrue(to.z > -1.0E-6, "never towards who struck: " + to);
            nearest = Math.min(nearest, to.length());
            furthest = Math.max(furthest, to.length());
            anySide |= Behaviours.away(Vec3.ZERO, s, random).x < -1;
        }
        assertTrue(nearest >= 3 - 1.0E-6 && nearest < 3.2 && furthest <= 8 + 1.0E-6 && furthest > 7.8, nearest + " to " + furthest);
        assertTrue(anySide, "to any side where nobody can say whence it came");
    }

    /** A creature that a mind drives: it writes down what it is told, and has no body to put anywhere. */
    private static final class Driven implements Answering {
        final List<String> told = new ArrayList<>();

        @Override
        public LivingEntity creature() {
            throw new AssertionError("it was to be moved");
        }

        @Override
        public ServerLevel level() {
            throw new AssertionError("no level");
        }

        @Override
        public RandomSource random() {
            return RandomSource.create(1);
        }

        @Override
        public Optional<LivingEntity> by() {
            return Optional.empty();
        }

        @Override
        public Vec3 way() {
            return SOUTH;
        }

        @Override
        public double dealt() {
            return 1;
        }

        @Override
        public Optional<Vec3> room(final Vec3 at) {
            return Optional.of(at);
        }

        @Override
        public boolean put(final Vec3 at) {
            throw new AssertionError("it was moved");
        }

        @Override
        public boolean driven() {
            return true;
        }

        @Override
        public boolean tell(final String word, final int ticks) {
            return told.add(word + " for " + ticks);
        }
    }

    @Test
    @SuppressWarnings("unchecked")
    void whoIsDrivenIsToldAWordAndNotMoved() {
        final Map<ResourceLocation, SpeciesBehaviour<?>> all = new HashMap<>();
        Behaviours.register(all::put);
        final var blink = (SpeciesBehaviour<Behaviours.Blinking>) all.get(ResourceLocation.parse("cantrip:blink_away"));
        final Driven d = new Driven();
        assertTrue(blink.struck(new Behaviours.Blinking(8, 4, Optional.of("dodge"), 30), d), "it has answered, so it rests");
        assertEquals(List.of("dodge for 30"), d.told);
    }

    @Test
    void eachIdIsOneBehavioursUntilTheyAreFixed() {
        final Pieces p = new Pieces();
        final RegisterCantripEvent e = new RegisterCantripEvent(p);
        final SpeciesBehaviour<?> hops = TestEnv.BEHAVIOURS.get(ResourceLocation.parse("other:hops"));
        e.behaviour(ResourceLocation.parse("other:hops"), hops);
        assertEquals(Set.of("cantrip:blink_away", "cantrip:turn_aside", "other:hops"), Set.copyOf(p.behaviours().keySet().stream().map(ResourceLocation::toString).toList()));
        for (final String taken : List.of("other:hops", "cantrip:turn_aside")) {
            assertThrows(IllegalArgumentException.class, () -> e.behaviour(ResourceLocation.parse(taken), hops), taken);
        }
        p.freeze();
        assertThrows(IllegalStateException.class, () -> e.behaviour(ResourceLocation.parse("other:late"), hops));
    }
}
