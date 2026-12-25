package dev.acemagex.effluvia.world;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;

class WritesTest {

    private static Exception wrapped(final Exception cause) {
        return new IllegalStateException("Exception while updating neighbours", cause);
    }

    /** The game wraps every neighbour's exception in the same place: one broken mod must not hide another. */
    @Test
    void tellsTwoFaultsApartInsideTheSameWrapper() {
        final Exception one = new IllegalStateException();
        final Exception other = new IllegalStateException();
        assertNotEquals(Writes.cause(wrapped(one)), Writes.cause(wrapped(other)));
        assertEquals(Writes.cause(one), Writes.cause(wrapped(one)));
    }
}
