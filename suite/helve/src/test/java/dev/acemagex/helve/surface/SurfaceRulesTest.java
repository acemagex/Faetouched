package dev.acemagex.helve.surface;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.helve.api.Answer;
import dev.acemagex.helve.api.Hold;
import dev.acemagex.helve.api.Part;
import java.util.Optional;
import java.util.OptionalInt;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The rules that need no game: revisions, holds, reach and the rate. */
class SurfaceRulesTest {

    // ---- revisions

    private int last;

    private PartBook<String> book(final int most) {
        return new PartBook<>(most, () -> ++last);
    }

    @Test
    void aSurfacePutAnewTakesNoClickMeantForTheOneBefore() {
        final PartBook<String> before = book(4);
        before.draw("gem", "a");
        final PartBook<String> after = book(4);
        after.draw("gem", "a");
        assertNotEquals(before.revision("gem"), after.revision("gem"));
    }

    @Test
    void drawingAgainKeepsTheRevisionAndAChangeRaisesIt() {
        final PartBook<String> b = book(4);
        b.draw("gem", "empty");
        final OptionalInt first = b.revision("gem");
        b.draw("gem", "warm");
        assertEquals(first, b.revision("gem"));
        assertEquals("warm", b.part("gem"));
        b.changed("gem", "warm");
        assertNotEquals(first, b.revision("gem"));
    }

    @Test
    void aChangeToOnePartLeavesTheOthersAlone() {
        final PartBook<String> b = book(4);
        b.draw("one", "a");
        b.draw("two", "a");
        final OptionalInt two = b.revision("two");
        b.changed("one", "b");
        assertEquals(two, b.revision("two"));
    }

    @Test
    void aPartPutBackIsNotTheOneThatWasSeen() {
        final PartBook<String> b = book(4);
        b.draw("gem", "a");
        final OptionalInt seen = b.revision("gem");
        assertTrue(b.drop("gem"));
        assertEquals(OptionalInt.empty(), b.revision("gem"));
        b.draw("gem", "a");
        assertNotEquals(seen, b.revision("gem"));
    }

    @Test
    void onlyARealChangeIsSent() {
        final PartBook<String> b = book(4);
        assertTrue(b.takeDirty(), "a new surface is sent once, even without parts");
        assertFalse(b.takeDirty());
        b.draw("gem", "a");
        assertTrue(b.takeDirty());
        b.draw("gem", "a");
        assertFalse(b.takeDirty());
        assertFalse(b.drop("none"));
        assertFalse(b.takeDirty());
    }

    @Test
    void aSurfaceHasAMostOfParts() {
        final PartBook<String> b = book(1);
        b.draw("one", "a");
        b.changed("one", "b");
        assertThrows(IllegalArgumentException.class, () -> b.draw("two", "a"));
    }

    // ---- holds

    private static int heldIn(final Press p, final int ticks) {
        int n = 0;
        for (int i = 0; i < ticks; i++) if (p.tick() == Press.Step.HELD) n++;
        return n;
    }

    @Test
    void aHoldCountsOnceWhenItsTicksAreFull() {
        final Press p = new Press(Hold.of(20), 1);
        assertEquals(0, heldIn(p, 19));
        assertEquals(Press.Step.HELD, p.tick());
        assertFalse(p.counting());
        assertEquals(0, heldIn(p, 100));
    }

    @Test
    void aRepeatingHoldCountsAgain() {
        assertEquals(5, heldIn(new Press(Hold.every(10), 1), 59));
    }

    @Test
    void aPlainPressIsNeverHeld() {
        final Press p = new Press(Hold.NONE, 1);
        assertFalse(p.counting());
        assertEquals(0, heldIn(p, 100));
    }

    @Test
    void aStoppedHoldStaysStopped() {
        final Press p = new Press(Hold.every(5), 1);
        assertEquals(0, heldIn(p, 4));
        p.stopCounting();
        assertEquals(0, heldIn(p, 50));
    }

    // ---- reach and rate

    private static final AABB BOX = new AABB(4, 0, 0, 5, 1, 1);

    private static PressGate.Who who(final double x) {
        return new PressGate.Who(true, true, false, new Vec3(x, 0.5, 0.5), 4.5);
    }

    @Test
    void reachIsMeasuredToTheNearestPointOfTheBox() {
        assertTrue(PressGate.near(who(-1.4), BOX));
        assertFalse(PressGate.near(who(-1.6), BOX));
        assertTrue(PressGate.near(who(4.5), BOX), "an eye inside the box");
    }

    @Test
    void theDeadTheWatchingAndMachinesWorkNothing() {
        final Vec3 eye = new Vec3(4, 0, 0);
        assertFalse(PressGate.near(new PressGate.Who(false, true, false, eye, 4.5), BOX));
        assertFalse(PressGate.near(new PressGate.Who(true, false, false, eye, 4.5), BOX));
        assertFalse(PressGate.near(new PressGate.Who(true, true, true, eye, 4.5), BOX));
    }

    @Test
    void tooManyMessagesInASecondAreDropped() {
        final PressGate.Rate r = new PressGate.Rate(3);
        for (int i = 0; i < 3; i++) assertTrue(r.take(100));
        assertFalse(r.take(119));
        assertTrue(r.take(120));
        assertTrue(r.take(5), "a clock that starts over does not lock a player out");
    }

    // ---- what an owner may say

    @Test
    void whatMakesNoSenseIsRefusedAtOnce() {
        assertThrows(IllegalArgumentException.class, () -> new Hold(0, true));
        assertThrows(IllegalArgumentException.class, () -> Hold.of(-1));
        assertThrows(IllegalArgumentException.class, () -> new Answer(true, Optional.of(Component.literal("why"))));
        for (final String key : new String[] {"", "Gem", "a b", "a".repeat(Part.MAX_KEY + 1)}) assertThrows(IllegalArgumentException.class, () -> Part.at(key, Vec3.ZERO, 1, 1));
        assertEquals("gem_1", Part.at("gem_1", Vec3.ZERO, 1, 1).key());
    }
}
