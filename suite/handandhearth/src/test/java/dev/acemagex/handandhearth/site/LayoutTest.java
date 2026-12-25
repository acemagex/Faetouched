package dev.acemagex.handandhearth.site;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import dev.acemagex.handandhearth.site.Layout.Spot;
import dev.acemagex.helve.api.Part;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class LayoutTest {

    private static final Spot BODY = new Spot(0, 0, 0, 1, 0.5, 0.5);
    private static final Spot PLACE = new Spot(0.25, 0.5, 0.125, 0.25, 0.5, 0.125);
    private static final Spot WHEEL = new Spot(-0.25, 0.5, 0, 0.25, 0.5, 0.5);
    private static final Spot ARROW = new Spot(0, 0.5, 0.2, 0.3, 0.1, 0.1);
    private static final Layout LAYOUT = new Layout(BODY, List.of(PLACE), Map.of("wheel", WHEEL), ARROW);

    private static void near(final Vec3 want, final Vec3 is) {
        assertTrue(want.distanceTo(is) < 1e-9, want + " but " + is);
    }

    /** From every side the block looks the same: a part is so far to the right and so far ahead of whoever stands at its front. */
    @Test
    void itTurnsWithTheBlock() {
        for (final Direction front : Direction.Plane.HORIZONTAL) {
            final Vec3 out = Vec3.atLowerCornerOf(front.getNormal());
            final Vec3 right = Vec3.atLowerCornerOf(front.getCounterClockWise().getNormal());
            near(right.scale(0.25).add(out.scale(0.125)).add(0, 0.5, 0), LAYOUT.at(0, front));
            near(out.scale(0.2).add(0, 0.5, 0), LAYOUT.arrow(front));
            final AABB box = LAYOUT.box(0, front);
            near(LAYOUT.at(0, front).add(0, 0.25, 0), box.getCenter());
            final boolean sideways = front.getAxis() == Direction.Axis.X;
            assertEquals(sideways ? 0.125 : 0.25, box.getXsize(), 1e-9);
            assertEquals(sideways ? 0.25 : 0.125, box.getZsize(), 1e-9);
            assertEquals(0.5, box.getYsize(), 1e-9);
        }
        assertEquals(0.125, LAYOUT.size(0), 1e-9);
        assertEquals(1, LAYOUT.count());
    }

    /** A circle on the ground reaches past its block. */
    @Test
    void aPlaceMayBeBesideTheBlock() {
        final Spot flat = new Spot(0, 0, 0, 1, 0.0625, 1);
        final Spot far = new Spot(2.75, 0, -2.75, 0.5, 0.5, 0.5);
        near(new Vec3(2.75, 0, -2.75), new Layout(flat, List.of(far), Map.of(), ARROW).at(0, Direction.SOUTH));
        refused(flat, new Spot(2.8, 0, 0, 0.5, 0.5, 0.5));
        refused(flat, new Spot(0, 0, 2.8, 0.5, 0.5, 0.5));
        refused(flat, new Spot(0, 2.6, 0, 0.5, 0.5, 0.5));
        refused(flat, new Spot(0, -3.1, 0, 0.5, 0.5, 0.5));
    }

    private static void refused(final Spot body, final Spot place) {
        assertThrows(IllegalArgumentException.class, () -> new Layout(body, List.of(place), Map.of(), ARROW));
    }

    /** The crosshair would meet the body before it. */
    @Test
    void nothingIsInsideTheBody() {
        final Spot inside = new Spot(0, 0.1, 0, 0.25, 0.4, 0.25);
        refused(BODY, inside);
        assertThrows(IllegalArgumentException.class, () -> new Layout(BODY, List.of(PLACE), Map.of("wheel", inside), ARROW));
        assertThrows(IllegalArgumentException.class, () -> new Layout(BODY, List.of(PLACE), Map.of(), inside));
        // one side out of it is enough
        assertEquals(1, new Layout(BODY, List.of(new Spot(0, 0.1, 0, 0.25, 0.41, 0.25)), Map.of(), ARROW).count());
    }

    @Test
    void whatNobodyCouldWorkIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 0, 0, 0.04, 1, 1));
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 0, 0, 1, 0.04, 1));
        assertThrows(IllegalArgumentException.class, () -> new Spot(0, 0, 0, 1, 1, 0.04));
        assertThrows(IllegalArgumentException.class, () -> new Layout(BODY, List.of(), Map.of(), ARROW));
        assertThrows(IllegalArgumentException.class, () -> new Layout(BODY, Collections.nCopies(41, PLACE), Map.of(), ARROW));
        refused(new Spot(0, 0, 0, 1, 1.1, 1), new Spot(0, 1.1, 0, 0.5, 0.5, 0.5));
        refused(new Spot(0.1, 0, 0, 1, 0.5, 0.5), PLACE);
        final Map<String, Spot> nine = new HashMap<>();
        for (int k = 0; k < 9; k++) nine.put("h" + k, WHEEL);
        assertThrows(IllegalArgumentException.class, () -> new Layout(BODY, List.of(PLACE), nine, ARROW));
        // with the arrow they are one more than Helve has room for
        nine.remove("h0");
        assertThrows(IllegalArgumentException.class, () -> new Layout(BODY, Collections.nCopies(40, PLACE), nine, ARROW));
        assertEquals(39, new Layout(BODY, Collections.nCopies(39, PLACE), nine, ARROW).count());
    }

    /** A handle's part has its name after a few letters more, and no longer a key than Helve takes. */
    @Test
    void aHandleHasANameAPartCanHave() {
        for (final String wrong : List.of("", "Wheel", "a b", "a".repeat(25))) {
            assertThrows(IllegalArgumentException.class, () -> new Layout(BODY, List.of(PLACE), Map.of(wrong, WHEEL), ARROW), wrong);
        }
        final String longest = "a".repeat(24);
        assertEquals(1, new Layout(BODY, List.of(PLACE), Map.of(longest, WHEEL), ARROW).handles().size());
        assertTrue(("handle_" + longest).length() <= Part.MAX_KEY);
    }
}
