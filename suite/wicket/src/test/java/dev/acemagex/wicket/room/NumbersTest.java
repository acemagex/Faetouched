package dev.acemagex.wicket.room;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** The castle may be quicker than the game: then it waits for this start's numbers, and never takes the last one's. */
class NumbersTest {

    @TempDir
    Path castle;

    @Test
    void theCastleWaitsForTheNumbersOfThisStart() throws Exception {
        Numbers.give(castle, new Numbers.Game(List.of("minecraft:block old:stone 7"), Set.of("old")));
        Numbers.notGiven(castle);
        final CompletableFuture<Map<ResourceLocation, Map<Integer, ResourceLocation>>> read = CompletableFuture.supplyAsync(() -> {
            try {
                return Numbers.read(castle);
            } catch (final java.io.IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        });
        Thread.sleep(300);
        assertFalse(read.isDone(), "it took numbers that were not given at this start");
        Numbers.give(castle, new Numbers.Game(List.of("minecraft:block new:stone 9"), Set.of("new")));
        assertEquals(Map.of(ResourceLocation.parse("minecraft:block"), Map.of(9, ResourceLocation.parse("new:stone"))), read.get(10, TimeUnit.SECONDS));
    }
}
