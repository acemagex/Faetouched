package net.faetouched.fixes.fix.immersiveportals;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class ViewOwnerTest {

    private final Object outer = new Object();
    private final Object inner = new Object();

    @Test
    void oneViewKeepsItsContentFrameAfterFrame() {
        final ViewOwner batch = new ViewOwner();
        assertTrue(batch.changed(outer));
        assertFalse(batch.changed(outer));
        assertFalse(batch.changed(outer));
    }

    @Test
    void aPortalsViewAndTheReturnFromItBothRefill() {
        final ViewOwner batch = new ViewOwner();
        batch.changed(outer);
        assertTrue(batch.changed(inner));
        assertTrue(batch.changed(outer));
    }

    /** Iris draws the shadow pass from other batches and another list every frame. */
    @Test
    void aShadowPassBetweenFramesRefillsNothing() {
        final ViewOwner main = new ViewOwner();
        final ViewOwner shadow = new ViewOwner();
        main.changed(outer);
        shadow.changed(inner);
        assertFalse(main.changed(outer));
        assertFalse(shadow.changed(inner));
    }
}
