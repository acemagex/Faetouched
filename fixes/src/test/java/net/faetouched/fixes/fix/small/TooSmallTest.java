package net.faetouched.fixes.fix.small;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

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
}
