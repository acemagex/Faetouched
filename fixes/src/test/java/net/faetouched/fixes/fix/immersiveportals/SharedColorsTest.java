package net.faetouched.fixes.fix.immersiveportals;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

class SharedColorsTest {

    private final SharedColors colors = new SharedColors();

    @Test
    void oneDimensionAndNoPortalKeepsTheCache() {
        assertFalse(colors.mustRefresh(1, false, 0));
        assertFalse(colors.mustRefresh(1, false, 1));
    }

    @Test
    void anotherLoadedDimensionAlwaysRefreshes() {
        assertTrue(colors.mustRefresh(2, false, 5));
    }

    @Test
    void aPortalRefreshesItselfAndThePlayersNextView() {
        assertTrue(colors.mustRefresh(1, true, 10));
        assertTrue(colors.mustRefresh(1, false, 10));
        assertTrue(colors.mustRefresh(1, false, 11));
        assertFalse(colors.mustRefresh(1, false, 12));
    }
}
