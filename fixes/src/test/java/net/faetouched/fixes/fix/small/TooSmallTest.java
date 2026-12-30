package net.faetouched.fixes.fix.small;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

class TooSmallTest {

    @Test
    void aQuarterAndBelowIsSmall() {
        assertTrue(TooSmall.is(0.0625F));
        assertTrue(TooSmall.is(0.25F));
        assertFalse(TooSmall.is(0.26F));
        assertFalse(TooSmall.is(1F));
        assertFalse(TooSmall.is(0F));
    }

    @Test
    void aLadderIsClimbedAtTheGamesOwnSpeed() {
        assertEquals(new Vec3(0.1, 0.2, 0.3), TooSmall.climbs(new Vec3(0.1, 0.5, 0.3)));
        assertEquals(new Vec3(0, -0.15, 0), TooSmall.climbs(new Vec3(0, -0.6, 0)));
        final Vec3 own = new Vec3(0, 0.2, 0);
        assertSame(own, TooSmall.climbs(own));
    }
}
