package net.faetouched.fixes.fix.lithostitched;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.concurrent.CompletableFuture;

import org.junit.jupiter.api.Test;

class StandInSeedTest {

    @Test
    void onlyTheThreadThatMakesTheStandInHasItsSeed() {
        assertNull(StandInSeed.current());
        final Long before = StandInSeed.begin(5);
        try {
            assertEquals(5L, StandInSeed.current());
            assertNull(CompletableFuture.supplyAsync(StandInSeed::current).join());
            final Long outer = StandInSeed.begin(6);
            assertEquals(6L, StandInSeed.current());
            StandInSeed.end(outer);
            assertEquals(5L, StandInSeed.current());
        } finally {
            StandInSeed.end(before);
        }
        assertNull(StandInSeed.current());
    }

    @Test
    void aFunctionWithoutASeedOfItsOwnTakesTheWorlds() {
        final StandInSeed.Own own = new StandInSeed.Own() {
            @Override
            public long faetouched_fixes$seedOr(long worldSeed) {
                return 5;
            }

            @Override
            public void faetouched_fixes$keep(long seed) {
            }
        };
        assertEquals(5, StandInSeed.of(own, 7));
        assertEquals(7, StandInSeed.of(new Object(), 7));
    }
}
